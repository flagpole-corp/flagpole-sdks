from __future__ import annotations

import pytest

from flagpole_sdk._cache import TTLCache


def test_set_get_delete() -> None:
    cache: TTLCache[str] = TTLCache(ttl=60)
    cache.set("a", "1")

    assert cache.get("a") == "1"
    assert len(cache) == 1

    cache.delete("a")
    assert cache.get("a") is None
    assert len(cache) == 0


def test_expiry(monkeypatch: pytest.MonkeyPatch) -> None:
    now = [1000.0]
    monkeypatch.setattr("flagpole_sdk._cache.time.monotonic", lambda: now[0])

    cache: TTLCache[str] = TTLCache(ttl=10)
    cache.set("a", "1")
    assert cache.get("a") == "1"

    now[0] += 11
    assert cache.get("a") is None


def test_clear() -> None:
    cache: TTLCache[int] = TTLCache(ttl=60)
    cache.set("a", 1)
    cache.set("b", 2)
    cache.clear()
    assert len(cache) == 0
