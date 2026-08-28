from __future__ import annotations

from datetime import datetime

from flagpole_sdk import FeatureFlag


def test_from_api_maps_fields() -> None:
    flag = FeatureFlag.from_api(
        {
            "_id": "abc123",
            "name": "new-checkout",
            "description": "The redesigned checkout",
            "isEnabled": True,
            "environments": ["production", "staging"],
            "conditions": {"percentage": 25},
            "createdAt": "2026-01-02T03:04:05.000Z",
        }
    )

    assert flag.id == "abc123"
    assert flag.name == "new-checkout"
    assert flag.is_enabled is True
    assert flag.environments == ["production", "staging"]
    assert flag.conditions["percentage"] == 25
    assert isinstance(flag.created_at, datetime)


def test_from_api_defaults_missing_fields() -> None:
    flag = FeatureFlag.from_api({"name": "x"})

    assert flag.id == ""
    assert flag.is_enabled is False
    assert flag.environments == []
    assert flag.conditions == {}
    assert flag.created_at is None


def test_non_boolean_is_enabled_is_false() -> None:
    assert FeatureFlag.from_api({"name": "x", "isEnabled": "true"}).is_enabled is False
    assert FeatureFlag.from_api({"name": "x", "isEnabled": 1}).is_enabled is False
