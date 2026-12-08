"""Targeting-rule evaluation, implementing ``spec/evaluation.md`` (version 1).

Pure and synchronous: no I/O, never raises.
"""

from __future__ import annotations

import re
from collections.abc import Mapping
from datetime import datetime, timezone
from typing import Any
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

_FNV_OFFSET = 0x811C9DC5
_FNV_PRIME = 0x01000193
_HAS_OFFSET = re.compile(r"(Z|[+-]\d{2}:?\d{2})$", re.IGNORECASE)


def fnv1a32(text: str) -> int:
    """32-bit FNV-1a over the UTF-8 bytes of ``text``."""
    value = _FNV_OFFSET
    for byte in text.encode("utf-8"):
        value ^= byte
        value = (value * _FNV_PRIME) & 0xFFFFFFFF
    return value


def _ctx_str(context: Mapping[str, Any], key: str) -> str | None:
    value = context.get(key)
    if value is None:
        return None
    if isinstance(value, bool):
        text = "true" if value else "false"
    elif isinstance(value, float) and value.is_integer():
        text = str(int(value))
    else:
        text = str(value)
    return text or None


def _str_list(value: Any) -> list[str] | None:
    if not isinstance(value, list):
        return None
    out = [v.strip() for v in value if isinstance(v, str) and v.strip()]
    return out or None


def _int_list(value: Any) -> list[int] | None:
    if not isinstance(value, list):
        return None
    out = [
        int(v)
        for v in value
        if isinstance(v, (int, float)) and not isinstance(v, bool)
    ]
    return out or None


def _parse_date(value: Any) -> datetime | bool | None:
    """``None`` when not specified, ``False`` when unparseable."""
    if value is None or value == "":
        return None
    if not isinstance(value, str):
        return False
    text = value.strip()
    if "T" in text and not _HAS_OFFSET.search(text):
        text += "Z"  # no offset means UTC
    try:
        parsed = datetime.fromisoformat(
            text.replace("Z", "+00:00").replace("z", "+00:00")
        )
    except ValueError:
        return False
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=timezone.utc)
    return parsed


def _eval_percentage(
    flag_name: str, condition: Mapping[str, Any], context: Mapping[str, Any]
) -> bool:
    value = condition.get("value")
    if not isinstance(value, (int, float)) or isinstance(value, bool):
        return False
    if value <= 0:
        return False
    if value >= 100:
        return True
    attribute = condition.get("attribute")
    if not isinstance(attribute, str) or not attribute:
        attribute = "userId"
    key = _ctx_str(context, attribute)
    if key is None:
        return False
    bucket = fnv1a32(f"{flag_name}.{key}") % 10000
    return bucket < value * 100


def _eval_user(rules: Mapping[str, Any], context: Mapping[str, Any]) -> bool:
    email = _ctx_str(context, "email")

    emails = _str_list(rules.get("email"))
    if emails is not None and (
        email is None or email.lower() not in {e.lower() for e in emails}
    ):
        return False

    domains = _str_list(rules.get("emailDomain"))
    if domains is not None:
        if email is None or "@" not in email:
            return False
        domain = email.rsplit("@", 1)[1].lower()
        if domain not in {d.lstrip("@").lower() for d in domains}:
            return False

    for field in ("userId", "userType", "tenantId"):
        allowed = _str_list(rules.get(field))
        if allowed is None:
            continue
        actual = _ctx_str(context, field)
        if actual is None or actual not in allowed:
            return False
    return True


def _eval_time(rules: Mapping[str, Any], now: datetime) -> bool:
    start = _parse_date(rules.get("startDate"))
    end = _parse_date(rules.get("endDate"))
    if start is False or end is False:
        return False
    if isinstance(start, datetime) and now < start:
        return False
    if isinstance(end, datetime) and now >= end:
        return False

    days = _int_list(rules.get("daysOfWeek"))
    hours = _int_list(rules.get("hours"))
    if days is None and hours is None:
        return True

    tz_name = rules.get("timeZone")
    if not isinstance(tz_name, str) or not tz_name:
        tz_name = "UTC"
    try:
        local = now.astimezone(ZoneInfo(tz_name))
    except (ZoneInfoNotFoundError, ValueError, KeyError):
        return False
    weekday = (local.weekday() + 1) % 7  # Sunday = 0
    if days is not None and weekday not in days:
        return False
    return not (hours is not None and local.hour not in hours)


def _eval_geo(rules: Mapping[str, Any], context: Mapping[str, Any]) -> bool:
    countries = _str_list(rules.get("countries"))
    regions = _str_list(rules.get("regions"))
    if countries is None and regions is None:
        return True
    in_list = True
    for allowed, key in ((countries, "country"), (regions, "region")):
        if allowed is None:
            continue
        actual = _ctx_str(context, key)
        if actual is None:
            return False
        if actual.lower() not in {a.lower() for a in allowed}:
            in_list = False
    return (not in_list) if rules.get("allowList") is False else in_list


def _eval_device(rules: Mapping[str, Any], context: Mapping[str, Any]) -> bool:
    for field, key, ignore_case in (
        ("browsers", "browser", True),
        ("os", "os", True),
        ("versions", "version", False),
    ):
        allowed = _str_list(rules.get(field))
        if allowed is None:
            continue
        actual = _ctx_str(context, key)
        if actual is None:
            return False
        if ignore_case:
            if actual.lower() not in {a.lower() for a in allowed}:
                return False
        elif actual not in allowed:
            return False
    return not (rules.get("mobile") is True and context.get("mobile") is not True)


def _eval_condition(
    flag_name: str, condition: Any, context: Mapping[str, Any], now: datetime
) -> bool:
    if not isinstance(condition, dict):
        return False
    rules = condition.get("rules")
    if not isinstance(rules, dict):
        rules = {}
    kind = condition.get("type")
    if kind == "percentage":
        return _eval_percentage(flag_name, condition, context)
    if kind == "user":
        return _eval_user(rules, context)
    if kind == "time":
        return _eval_time(rules, now)
    if kind == "geo":
        return _eval_geo(rules, context)
    if kind == "device":
        return _eval_device(rules, context)
    return False  # unknown types, including "custom", fail closed


def evaluate_conditions(
    flag_name: str,
    conditions: Any,
    context: Mapping[str, Any] | None = None,
    now: datetime | None = None,
) -> bool:
    """Apply a flag's targeting conditions (spec steps 3-4).

    Callers handle ``is_enabled`` and the environment check first.
    """
    try:
        if not isinstance(conditions, dict):
            return True
        items = conditions.get("conditions")
        if not isinstance(items, list) or not items:
            return True
        moment = now or datetime.now(timezone.utc)
        if moment.tzinfo is None:
            moment = moment.replace(tzinfo=timezone.utc)
        ctx: Mapping[str, Any] = context or {}
        results = [_eval_condition(flag_name, c, ctx, moment) for c in items]
        if conditions.get("operator") == "OR":
            return any(results)
        return all(results)
    except Exception:
        return False
