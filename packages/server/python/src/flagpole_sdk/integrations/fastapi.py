"""FastAPI integration. Requires ``flagpole-sdk[fastapi]``.

::

    from fastapi import Depends, FastAPI
    from flagpole_sdk import FlagpoleClient
    from flagpole_sdk.integrations.fastapi import FlagpoleDep, feature_enabled, require_feature_flag

    client = FlagpoleClient("fp_live_...")

    app = FastAPI(on_startup=[client.initialize], on_shutdown=[client.close])
    flagpole = FlagpoleDep(client)

    @app.get("/dashboard")
    def dashboard(fp: FlagpoleClient = Depends(flagpole)):
        return {"advanced": fp.is_feature_enabled("advanced-dashboard")}

    @app.get("/new-ui")
    def new_ui(on: bool = Depends(flagpole.flag("new-ui"))):
        return {"new_ui": on}

    @app.get("/beta", dependencies=[Depends(flagpole.require("beta-access"))])
    def beta():
        return {"ok": True}
"""

from __future__ import annotations

from collections.abc import Callable

from fastapi import HTTPException, status

from ..client import FlagpoleClient


class FlagpoleDep:
    """Bundles a :class:`FlagpoleClient` into FastAPI dependencies."""

    def __init__(self, client: FlagpoleClient) -> None:
        self._client = client

    def __call__(self) -> FlagpoleClient:
        """`Depends(flagpole)` → the client itself."""
        return self._client

    def flag(self, flag_name: str) -> Callable[[], bool]:
        """`Depends(flagpole.flag("x"))` → ``bool``."""

        def dependency() -> bool:
            return self._client.is_feature_enabled(flag_name)

        return dependency

    def require(
        self, flag_name: str, *, status_code: int = status.HTTP_404_NOT_FOUND
    ) -> Callable[[], None]:
        """A dependency that 404s (by default) unless ``flag_name`` is enabled."""

        def dependency() -> None:
            if not self._client.is_feature_enabled(flag_name):
                raise HTTPException(status_code=status_code)

        return dependency


def feature_enabled(client: FlagpoleClient, flag_name: str) -> Callable[[], bool]:
    """Standalone equivalent of :meth:`FlagpoleDep.flag`."""

    def dependency() -> bool:
        return client.is_feature_enabled(flag_name)

    return dependency


def require_feature_flag(
    client: FlagpoleClient,
    flag_name: str,
    *,
    status_code: int = status.HTTP_404_NOT_FOUND,
) -> Callable[[], None]:
    """Standalone equivalent of :meth:`FlagpoleDep.require`."""

    def dependency() -> None:
        if not client.is_feature_enabled(flag_name):
            raise HTTPException(status_code=status_code)

    return dependency
