"""Logging helper."""

from __future__ import annotations

import logging

_DEFAULT_NAME = "flagpole_sdk"


def get_logger(logger: logging.Logger | None = None) -> logging.Logger:
    if logger is not None:
        return logger
    log = logging.getLogger(_DEFAULT_NAME)
    if not log.handlers:
        # Library best practice: attach a NullHandler so we never configure the
        # root logger for the host application.
        log.addHandler(logging.NullHandler())
    return log
