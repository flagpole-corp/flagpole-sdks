"""Exceptions raised by the Flagpole SDK."""

from __future__ import annotations


class FlagpoleError(Exception):
    """Base class for all Flagpole SDK errors."""


class FlagpoleAPIError(FlagpoleError):
    """The Flagpole REST API returned a non-2xx response."""

    def __init__(self, status_code: int, body: str) -> None:
        self.status_code = status_code
        self.body = body
        super().__init__(f"Flagpole API returned {status_code}: {body[:200]}")


class FlagpoleNotInitializedError(FlagpoleError):
    """A method was called before :meth:`FlagpoleClient.initialize`."""

    def __init__(self) -> None:
        super().__init__(
            "FlagpoleClient.initialize() must be called before reading flags"
        )


class FeatureDisabledError(FlagpoleError):
    """Raised by ``require_feature_flag`` when a gated feature is off."""

    def __init__(self, flag_name: str) -> None:
        self.flag_name = flag_name
        super().__init__(f"Feature '{flag_name}' is not enabled")
