"""Shared cases from spec/evaluation-vectors.json, run against the Python evaluator."""

from __future__ import annotations

import json
from datetime import datetime
from pathlib import Path
from typing import Any

import pytest

from flagpole_sdk import evaluate_conditions, fnv1a32

_VECTORS_PATH = Path(__file__).resolve().parents[4] / "spec" / "evaluation-vectors.json"
_VECTORS: dict[str, Any] = json.loads(_VECTORS_PATH.read_text(encoding="utf-8"))


def _instant(value: str) -> datetime:
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


@pytest.mark.parametrize("vector", _VECTORS["fnv1a32"], ids=lambda v: repr(v["input"]))
def test_fnv1a32(vector: dict[str, Any]) -> None:
    value = fnv1a32(vector["input"])
    if "expected" in vector:
        assert value == vector["expected"]
    if "expected_mod_10000" in vector:
        assert value % 10000 == vector["expected_mod_10000"]


@pytest.mark.parametrize("case", _VECTORS["cases"], ids=lambda c: c["name"])
def test_shared_vector(case: dict[str, Any]) -> None:
    now = _instant(case.get("now") or _VECTORS["defaultNow"])
    result = evaluate_conditions(
        case.get("flag") or "rollout", case["conditions"], case["context"], now
    )
    assert result is case["expected"]


def test_none_context_is_empty() -> None:
    conditions = {
        "operator": "AND",
        "conditions": [{"type": "user", "rules": {"tenantId": ["a"]}}],
    }
    assert evaluate_conditions("f", conditions, None) is False


def test_bucket_is_stable_as_percentage_grows() -> None:
    steps = [5, 10, 25, 50, 75, 100]

    def enabled_at(p: int) -> bool:
        conditions = {"conditions": [{"type": "percentage", "value": p}]}
        return evaluate_conditions("grow", conditions, {"userId": "u-77"})

    first_on = next(i for i, p in enumerate(steps) if enabled_at(p))
    assert all(enabled_at(p) for p in steps[first_on:])
