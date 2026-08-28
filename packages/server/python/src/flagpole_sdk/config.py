"""Backend configuration for the Flagpole SDK."""

from __future__ import annotations

from enum import Enum

# The recognised flag environments. A flag with an empty ``environments`` list
# always applies.
ENVIRONMENTS: tuple[str, ...] = ("development", "staging", "production")


class FlagpoleEnvironment(str, Enum):
    """Which Flagpole backend the client talks to.

    This is distinct from the *flag* environments passed to
    :class:`~flagpole_sdk.client.FlagpoleClient` (``environments=``), which
    filter which flags are loaded.
    """

    DEVELOPMENT = "development"
    STAGING = "staging"
    PRODUCTION = "production"

    @property
    def api_url(self) -> str:
        return _API_URLS[self]

    @property
    def socket_url(self) -> str:
        return _SOCKET_URLS[self]


_API_URLS = {
    FlagpoleEnvironment.DEVELOPMENT: "http://localhost:5000",
    FlagpoleEnvironment.STAGING: "https://api.staging.useflagpole.dev",
    FlagpoleEnvironment.PRODUCTION: "https://useflagpole-api.onrender.com",
}

_SOCKET_URLS = {
    FlagpoleEnvironment.DEVELOPMENT: "http://localhost:5000",
    FlagpoleEnvironment.STAGING: "https://api.staging.useflagpole.dev",
    FlagpoleEnvironment.PRODUCTION: "https://useflagpole-api.onrender.com",
}

DEFAULT_CACHE_TTL = 300.0
DEFAULT_REQUEST_TIMEOUT = 10.0
DEFAULT_RETRIES = 3
RECONNECTION_ATTEMPTS = 5
