"""Minimal usage of the Flagpole Python SDK."""

from __future__ import annotations

from flagpole_sdk import FlagpoleClient

with FlagpoleClient(
    "fp_live_your_api_key",
    environments=["production"],
    fallbacks={"new-checkout": False},
) as client:
    if client.is_feature_enabled("new-checkout"):
        print("new checkout is on")

    flag = client.get_flag("new-checkout")
    if flag is not None:
        print(f"conditions: {flag.conditions}")

    print(client.status)
