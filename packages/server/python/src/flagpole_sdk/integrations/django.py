"""Django integration. Requires ``flagpole-sdk[django]``.

settings.py::

    INSTALLED_APPS = [..., "flagpole_sdk.integrations.django"]
    MIDDLEWARE = [..., "flagpole_sdk.integrations.django.FlagpoleMiddleware"]
    FLAGPOLE_API_KEY = "fp_live_..."
    FLAGPOLE_ENVIRONMENTS = ["production"]

views.py::

    from flagpole_sdk.integrations.django import require_feature_flag

    @require_feature_flag("beta-access")
    def beta(request):
        return JsonResponse({"ok": True})

    def dashboard(request):
        return JsonResponse({"advanced": request.flagpole.is_feature_enabled("advanced-dashboard")})
"""

from __future__ import annotations

import functools
from collections.abc import Callable
from typing import Any, TypeVar

from django.apps import AppConfig
from django.conf import settings
from django.http import Http404, HttpRequest, HttpResponse

from ..client import FlagpoleClient

_F = TypeVar("_F", bound=Callable[..., Any])

_client: FlagpoleClient | None = None


class FlagpoleAppConfig(AppConfig):
    name = "flagpole_sdk.integrations.django"
    label = "flagpole_sdk"
    verbose_name = "Flagpole"

    def ready(self) -> None:
        get_client()


def get_client() -> FlagpoleClient:
    """The process-wide client, created and initialised on first use."""
    global _client
    if _client is None:
        client = FlagpoleClient(
            settings.FLAGPOLE_API_KEY,
            environments=getattr(settings, "FLAGPOLE_ENVIRONMENTS", None),
        )
        client.initialize()
        _client = client
    return _client


class FlagpoleMiddleware:
    """Attaches the client to every request as ``request.flagpole``."""

    def __init__(
        self, get_response: Callable[[HttpRequest], HttpResponse]
    ) -> None:
        self._get_response = get_response
        self._client = get_client()

    def __call__(self, request: HttpRequest) -> HttpResponse:
        request.flagpole = self._client  # type: ignore[attr-defined]
        return self._get_response(request)


def require_feature_flag(flag_name: str) -> Callable[[_F], _F]:
    """Raise :class:`~django.http.Http404` unless ``flag_name`` is enabled."""

    def decorator(view: _F) -> _F:
        @functools.wraps(view)
        def wrapper(request: HttpRequest, *args: Any, **kwargs: Any) -> Any:
            if not get_client().is_feature_enabled(flag_name):
                raise Http404
            return view(request, *args, **kwargs)

        return wrapper  # type: ignore[return-value]

    return decorator
