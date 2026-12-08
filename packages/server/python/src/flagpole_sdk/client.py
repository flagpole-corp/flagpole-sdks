"""The Flagpole feature-flag client."""

from __future__ import annotations

import contextlib
import logging
import threading
from types import TracebackType
from typing import TYPE_CHECKING, Any
from urllib.parse import quote

import requests

from ._cache import TTLCache
from ._logging import get_logger
from .config import (
    DEFAULT_CACHE_TTL,
    DEFAULT_REQUEST_TIMEOUT,
    ENVIRONMENTS,
    RECONNECTION_ATTEMPTS,
    FlagpoleEnvironment,
)
from .errors import FlagpoleAPIError
from .evaluate import evaluate_conditions
from .models import EvaluationContext, FeatureFlag

if TYPE_CHECKING:
    import socketio

#: Response header naming the API key's environment (spec/evaluation.md).
_ENVIRONMENT_HEADER = "X-Flagpole-Environment"


class FlagpoleClient:
    """Loads feature flags from Flagpole and keeps them current over a WebSocket.

    After :meth:`initialize`, :meth:`is_feature_enabled` is a pure in-memory
    lookup with no I/O, so it is safe to call from sync or async code and hot
    paths. Real-time updates are handled on a background thread by
    ``python-socketio``.

    ::

        client = FlagpoleClient("fp_live_...", environments=["production"])
        client.initialize()
        if client.is_feature_enabled("new-checkout"):
            ...
        client.close()

    Or as a context manager::

        with FlagpoleClient("fp_live_...") as client:
            client.is_feature_enabled("new-checkout")
    """

    def __init__(
        self,
        api_key: str,
        *,
        environments: list[str] | None = None,
        environment: FlagpoleEnvironment | str = FlagpoleEnvironment.PRODUCTION,
        cache_enabled: bool = True,
        cache_ttl: float = DEFAULT_CACHE_TTL,
        fallbacks: dict[str, bool] | None = None,
        timeout: float = DEFAULT_REQUEST_TIMEOUT,
        enable_realtime: bool = True,
        logger: logging.Logger | None = None,
        session: requests.Session | None = None,
    ) -> None:
        if not api_key:
            raise ValueError("api_key is required")

        self._api_key = api_key
        self._environment = (
            environment
            if isinstance(environment, FlagpoleEnvironment)
            else FlagpoleEnvironment(environment)
        )
        self._env_filter = list(environments) if environments else list(ENVIRONMENTS)
        # Set from X-Flagpole-Environment when the API key is scoped to one
        # environment; it replaces _env_filter (spec/evaluation.md).
        self._server_environment: str | None = None
        self._fallbacks = dict(fallbacks or {})
        self._timeout = timeout
        self._enable_realtime = enable_realtime
        self._log = get_logger(logger)
        self._session = session or requests.Session()
        self._owns_session = session is None
        self._cache: TTLCache[FeatureFlag] | None = (
            TTLCache(cache_ttl) if cache_enabled else None
        )

        self._flags: dict[str, FeatureFlag] = {}
        self._lock = threading.RLock()
        self._initialized = False
        self._sio: socketio.Client | None = None

    # -- lifecycle ---------------------------------------------------------

    def initialize(self) -> None:
        """Fetch the initial flag set and, if enabled, open the WebSocket.

        Idempotent — a second call refreshes over REST.
        """
        with self._lock:
            first_time = not self._initialized
            self._fetch_flags()
            self._initialized = True

        if first_time and self._enable_realtime:
            self._connect_socket()

    def refresh(self) -> None:
        """Re-fetch every flag over REST. Does not touch the WebSocket."""
        with self._lock:
            self._fetch_flags()

    def close(self) -> None:
        """Disconnect the WebSocket and release resources."""
        if self._sio is not None:
            with contextlib.suppress(Exception):
                self._sio.disconnect()
            self._sio = None
        if self._owns_session:
            self._session.close()
        if self._cache is not None:
            self._cache.clear()
        with self._lock:
            self._flags = {}
            self._initialized = False

    def __enter__(self) -> FlagpoleClient:
        self.initialize()
        return self

    def __exit__(
        self,
        exc_type: type[BaseException] | None,
        exc: BaseException | None,
        tb: TracebackType | None,
    ) -> None:
        self.close()

    # -- reads -----------------------------------------------------------

    def is_feature_enabled(
        self, flag_name: str, context: EvaluationContext | None = None
    ) -> bool:
        """Whether ``flag_name`` is on for this client's environments.

        Returns the configured fallback (default ``False``) for unknown flags,
        flags that are off, or flags that do not target this client's
        environments. Never raises.
        """
        flag = self.get_flag(flag_name)
        if flag is None:
            fallback = self._fallbacks.get(flag_name, False)
            self._log.debug(
                "flag %r not found, using fallback %s", flag_name, fallback
            )
            return fallback
        return self._evaluate(flag, context)

    def get_flag(self, flag_name: str) -> FeatureFlag | None:
        """The full :class:`FeatureFlag`, or ``None`` if it is not loaded."""
        if not self._initialized:
            self._log.warning(
                "get_flag(%r) called before initialize()", flag_name
            )
            return None
        if self._cache is not None:
            cached = self._cache.get(flag_name)
            if cached is not None:
                return cached
        with self._lock:
            flag = self._flags.get(flag_name)
        if flag is not None and self._cache is not None:
            self._cache.set(flag_name, flag)
        return flag

    def get_all_flags(self) -> dict[str, FeatureFlag]:
        """A copy of every loaded flag, keyed by name."""
        with self._lock:
            return dict(self._flags)

    @property
    def is_connected(self) -> bool:
        return self._sio is not None and self._sio.connected

    @property
    def status(self) -> dict[str, Any]:
        with self._lock:
            flag_count = len(self._flags)
        return {
            "initialized": self._initialized,
            "flag_count": flag_count,
            "cache_size": len(self._cache) if self._cache is not None else 0,
            "connected": self.is_connected,
            "environment": self._environment.value,
            "environments": self.environments,
        }

    @property
    def environments(self) -> list[str]:
        """The environments this client evaluates for.

        The API key's environment when the server reports one, otherwise the
        configured list.
        """
        if self._server_environment:
            return [self._server_environment]
        return list(self._env_filter)

    # -- internals -----------------------------------------------------

    def _fetch_flags(self) -> None:
        url = f"{self._environment.api_url}/api/feature-flags/sdk"
        try:
            resp = self._session.get(
                url,
                params={"environments": ",".join(self._env_filter)},
                headers={"x-api-key": self._api_key},
                timeout=self._timeout,
            )
        except requests.RequestException as exc:
            self._log.error("failed to fetch flags: %s", exc)
            raise

        if not resp.ok:
            raise FlagpoleAPIError(resp.status_code, resp.text)

        self._apply_server_environment(resp.headers.get(_ENVIRONMENT_HEADER))

        payload = resp.json()
        if not isinstance(payload, list):
            raise FlagpoleAPIError(
                resp.status_code, f"expected a JSON array, got {type(payload).__name__}"
            )

        flags = {
            flag.name: flag
            for flag in (FeatureFlag.from_api(item) for item in payload)
            if self._matches_environment(flag)
        }
        with self._lock:
            self._flags = flags
        if self._cache is not None:
            self._cache.clear()
            for name, flag in flags.items():
                self._cache.set(name, flag)
        self._log.info("loaded %d feature flags", len(flags))

    def _connect_socket(self) -> None:
        try:
            import socketio
        except ImportError:  # pragma: no cover - socketio is a hard dependency
            self._log.warning("python-socketio not installed; realtime disabled")
            return

        sio = socketio.Client(
            reconnection=True,
            reconnection_attempts=RECONNECTION_ATTEMPTS,
            logger=False,
            engineio_logger=False,
        )

        @sio.event
        def connect() -> None:  # pragma: no cover - needs a live server
            self._log.info("websocket connected")

        @sio.event
        def connect_error(data: Any) -> None:  # pragma: no cover
            self._log.warning("websocket connection error: %s", data)

        @sio.event
        def disconnect() -> None:  # pragma: no cover
            self._log.info("websocket disconnected")

        @sio.on("featureFlags")
        def _on_all(data: Any) -> None:  # pragma: no cover
            if isinstance(data, list):
                self.replace_flags(
                    [FeatureFlag.from_api(i) for i in data if isinstance(i, dict)]
                )

        @sio.on("featureFlagUpdate")
        def _on_update(data: Any) -> None:  # pragma: no cover
            if isinstance(data, dict):
                self.apply_flag_update(FeatureFlag.from_api(data))

        @sio.on("featureFlagDelete")
        def _on_delete(data: Any) -> None:  # pragma: no cover
            if data is not None:
                self.apply_flag_delete(str(data))

        query = quote(",".join(self._env_filter))
        try:
            sio.connect(
                f"{self._environment.socket_url}?environments={query}",
                auth={"apiKey": self._api_key},
                transports=["websocket", "polling"],
                wait=True,
                wait_timeout=10,
            )
            self._sio = sio
        except Exception as exc:  # realtime is best effort
            self._log.warning("websocket connect failed: %s", exc)

    # -- flag-set mutation (also the socket event handlers) --------------

    def replace_flags(self, flags: list[FeatureFlag]) -> None:
        """Replace the entire flag set. Also used by the ``featureFlags`` event."""
        new = {f.name: f for f in flags if self._matches_environment(f)}
        with self._lock:
            self._flags = new
        if self._cache is not None:
            self._cache.clear()
            for name, flag in new.items():
                self._cache.set(name, flag)

    def apply_flag_update(self, flag: FeatureFlag) -> None:
        """Upsert one flag. Also used by the ``featureFlagUpdate`` event."""
        with self._lock:
            if not self._matches_environment(flag):
                self._flags.pop(flag.name, None)
                if self._cache is not None:
                    self._cache.delete(flag.name)
                return
            self._flags[flag.name] = flag
        if self._cache is not None:
            self._cache.set(flag.name, flag)

    def apply_flag_delete(self, flag_id: str) -> None:
        """Remove a flag by id. Also used by the ``featureFlagDelete`` event."""
        with self._lock:
            name = next(
                (n for n, f in self._flags.items() if f.id == flag_id), None
            )
            if name is None:
                return
            del self._flags[name]
        if self._cache is not None:
            self._cache.delete(name)

    def _apply_server_environment(self, header: str | None) -> None:
        value = (header or "").strip()
        scoped = value if value and value != "*" else None
        if scoped and scoped != self._server_environment:
            self._log.debug(
                "API key is scoped to environment %r; it replaces the configured "
                "environments",
                scoped,
            )
        self._server_environment = scoped

    def _matches_environment(self, flag: FeatureFlag) -> bool:
        if not flag.environments:
            return True
        environments = self.environments
        return any(env in environments for env in flag.environments)

    def _evaluate(
        self, flag: FeatureFlag, context: EvaluationContext | None
    ) -> bool:
        if not flag.is_enabled or not self._matches_environment(flag):
            return False
        # Targeting rules (spec/evaluation.md).
        return evaluate_conditions(flag.name, flag.conditions, context)
