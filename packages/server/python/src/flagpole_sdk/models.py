"""Data models for the Flagpole SDK."""

from __future__ import annotations

from dataclasses import dataclass, field
from datetime import datetime
from typing import Any


@dataclass(frozen=True)
class FeatureFlag:
    """A single feature flag as returned by the Flagpole API."""

    id: str
    name: str
    is_enabled: bool
    description: str = ""
    project: str = ""
    organization: str = ""
    conditions: dict[str, Any] = field(default_factory=dict)
    environments: list[str] = field(default_factory=list)
    created_at: datetime | None = None
    updated_at: datetime | None = None

    @classmethod
    def from_api(cls, payload: dict[str, Any]) -> FeatureFlag:
        return cls(
            id=str(payload.get("_id") or payload.get("id") or ""),
            name=str(payload.get("name") or ""),
            is_enabled=payload.get("isEnabled") is True,
            description=str(payload.get("description") or ""),
            project=str(payload.get("project") or ""),
            organization=str(payload.get("organization") or ""),
            conditions=dict(payload["conditions"])
            if isinstance(payload.get("conditions"), dict)
            else {},
            environments=[str(e) for e in payload["environments"]]
            if isinstance(payload.get("environments"), list)
            else [],
            created_at=_parse_dt(payload.get("createdAt")),
            updated_at=_parse_dt(payload.get("updatedAt")),
        )


def _parse_dt(value: Any) -> datetime | None:
    if not isinstance(value, str) or not value:
        return None
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None


# An evaluation context is a free-form mapping. These keys are recognised by the
# backend's targeting rules; any other key is passed through.
EvaluationContext = dict[str, Any]
