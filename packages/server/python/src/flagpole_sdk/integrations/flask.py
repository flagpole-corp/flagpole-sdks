"""Flask integration. Requires ``flagpole-sdk[flask]``.

::

    from flask import Flask
    from flagpole_sdk import FlagpoleClient
    from flagpole_sdk.integrations.flask import Flagpole, require_feature_flag

    app = Flask(__name__)
    flagpole = Flagpole(app, client=FlagpoleClient("fp_live_..."))

    @app.get("/beta")
    @require_feature_flag("beta-access")
    def beta():
        return {"ok": True}

    @app.get("/dashboard")
    def dashboard():
        from flask import g
        return {"advanced": g.flagpole.is_feature_enabled("advanced-dashboard")}
"""

from __future__ import annotations

import functools
from collections.abc import Callable
from typing import Any, TypeVar

from flask import Flask, abort, g

from ..client import FlagpoleClient

_F = TypeVar("_F", bound=Callable[..., Any])

_EXT_KEY = "flagpole"


class Flagpole:
    """Flask extension that exposes a :class:`FlagpoleClient` as ``g.flagpole``."""

    def __init__(
        self,
        app: Flask | None = None,
        *,
        client: FlagpoleClient | None = None,
        auto_initialize: bool = True,
    ) -> None:
        self._client = client
        self._auto_initialize = auto_initialize
        if app is not None:
            self.init_app(app)

    def init_app(self, app: Flask) -> None:
        client = self._client
        if client is None:
            api_key = app.config["FLAGPOLE_API_KEY"]
            environments = app.config.get("FLAGPOLE_ENVIRONMENTS")
            client = FlagpoleClient(api_key, environments=environments)
        if self._auto_initialize:
            client.initialize()

        app.extensions[_EXT_KEY] = client

        @app.before_request
        def _attach() -> None:
            g.flagpole = client

        app.teardown_appcontext(lambda _exc: g.pop("flagpole", None))

    @property
    def client(self) -> FlagpoleClient:
        if self._client is None:
            raise RuntimeError("Flagpole extension is not initialised")
        return self._client


def current_client() -> FlagpoleClient:
    """The client attached to the current app context."""
    from flask import current_app

    client = current_app.extensions.get(_EXT_KEY)
    if client is None:
        raise RuntimeError(
            "Flagpole extension not registered — call Flagpole(app)"
        )
    return client  # type: ignore[return-value]


def require_feature_flag(
    flag_name: str, *, status_code: int = 404
) -> Callable[[_F], _F]:
    """Abort the request with ``status_code`` unless ``flag_name`` is enabled."""

    def decorator(view: _F) -> _F:
        @functools.wraps(view)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            if not current_client().is_feature_enabled(flag_name):
                abort(status_code)
            return view(*args, **kwargs)

        return wrapper  # type: ignore[return-value]

    return decorator
