"""Flagpole feature-flag SDK for Python.

::

    from flagpole_sdk import FlagpoleClient

    client = FlagpoleClient("fp_live_your_api_key", environments=["production"])
    client.initialize()
    client.is_feature_enabled("new-checkout")

Framework helpers live in ``flagpole_sdk.integrations`` and need the relevant
extra (``flagpole-sdk[flask]`` / ``[fastapi]`` / ``[django]``).
"""

from __future__ import annotations

from .client import FlagpoleClient
from .config import ENVIRONMENTS, FlagpoleEnvironment
from .decorators import require_feature_flag
from .errors import (
    FeatureDisabledError,
    FlagpoleAPIError,
    FlagpoleError,
    FlagpoleNotInitializedError,
)
from .evaluate import evaluate_conditions, fnv1a32
from .models import EvaluationContext, FeatureFlag

__version__ = "0.0.1"

__all__ = [
    "ENVIRONMENTS",
    "EvaluationContext",
    "FeatureDisabledError",
    "FeatureFlag",
    "FlagpoleAPIError",
    "FlagpoleClient",
    "FlagpoleEnvironment",
    "FlagpoleError",
    "FlagpoleNotInitializedError",
    "__version__",
    "evaluate_conditions",
    "fnv1a32",
    "require_feature_flag",
]
