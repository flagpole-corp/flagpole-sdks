"""Framework-agnostic feature-flag gating."""

from __future__ import annotations

import functools
from collections.abc import Callable
from typing import TYPE_CHECKING, Any, TypeVar

from .errors import FeatureDisabledError

if TYPE_CHECKING:
    from .client import FlagpoleClient

_F = TypeVar("_F", bound=Callable[..., Any])


def require_feature_flag(
    client: FlagpoleClient,
    flag_name: str,
    *,
    on_disabled: Callable[[], Any] | None = None,
) -> Callable[[_F], _F]:
    """Only run the wrapped callable when ``flag_name`` is enabled.

    Works with any function. When the flag is off it calls ``on_disabled`` (if
    given) and returns its result, otherwise raises
    :class:`~flagpole_sdk.errors.FeatureDisabledError` — map that to your
    framework's error response.

    ::

        @require_feature_flag(client, "beta-export")
        def export_report(): ...
    """

    def decorator(func: _F) -> _F:
        @functools.wraps(func)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            if client.is_feature_enabled(flag_name):
                return func(*args, **kwargs)
            if on_disabled is not None:
                return on_disabled()
            raise FeatureDisabledError(flag_name)

        return wrapper  # type: ignore[return-value]

    return decorator
