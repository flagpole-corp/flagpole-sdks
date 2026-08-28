"""A tiny in-memory TTL cache."""

from __future__ import annotations

import threading
import time
from typing import Generic, TypeVar

_T = TypeVar("_T")


class TTLCache(Generic[_T]):
    """Thread-safe key/value store where entries expire after ``ttl`` seconds."""

    def __init__(self, ttl: float) -> None:
        self._ttl = ttl
        self._data: dict[str, tuple[_T, float]] = {}
        self._lock = threading.Lock()

    def get(self, key: str) -> _T | None:
        with self._lock:
            entry = self._data.get(key)
            if entry is None:
                return None
            value, expires_at = entry
            if time.monotonic() > expires_at:
                del self._data[key]
                return None
            return value

    def set(self, key: str, value: _T, ttl: float | None = None) -> None:
        with self._lock:
            self._data[key] = (
                value,
                time.monotonic() + (ttl if ttl is not None else self._ttl),
            )

    def delete(self, key: str) -> None:
        with self._lock:
            self._data.pop(key, None)

    def clear(self) -> None:
        with self._lock:
            self._data.clear()

    def __len__(self) -> int:
        with self._lock:
            return len(self._data)
