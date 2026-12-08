from __future__ import annotations

import json

import pytest
import responses

from flagpole_sdk import (
    FeatureFlag,
    FlagpoleAPIError,
    FlagpoleClient,
    FlagpoleEnvironment,
)

_SDK_URL = f"{FlagpoleEnvironment.PRODUCTION.api_url}/api/feature-flags/sdk"


def _flag(name: str, *, enabled: bool = True, envs: list[str] | None = None) -> dict:
    return {
        "_id": name,
        "name": name,
        "isEnabled": enabled,
        "environments": envs or [],
    }


def _client(payload: list[dict], *, status: int = 200, **kwargs) -> FlagpoleClient:
    responses.add(responses.GET, _SDK_URL, body=json.dumps(payload), status=status)
    return FlagpoleClient(
        "fp_test",
        environment=FlagpoleEnvironment.PRODUCTION,
        enable_realtime=False,
        **kwargs,
    )


@responses.activate
def test_initialize_loads_flags() -> None:
    client = _client([_flag("a")])
    client.initialize()

    assert client.status["initialized"] is True
    assert client.get_all_flags().keys() == {"a"}
    assert client.is_feature_enabled("a") is True
    client.close()


@responses.activate
def test_unknown_flag_returns_fallback() -> None:
    client = _client([], fallbacks={"maybe": True})
    client.initialize()

    assert client.is_feature_enabled("missing") is False
    assert client.is_feature_enabled("maybe") is True
    assert client.get_flag("missing") is None
    client.close()


@responses.activate
def test_disabled_flag_is_false() -> None:
    client = _client([_flag("a", enabled=False)])
    client.initialize()

    assert client.get_flag("a") is not None
    assert client.is_feature_enabled("a") is False
    client.close()


@responses.activate
def test_environment_targeting() -> None:
    client = _client(
        [_flag("prod-only", envs=["production"]), _flag("dev-only", envs=["development"])],
        environments=["production"],
    )
    client.initialize()

    assert client.is_feature_enabled("prod-only") is True
    assert client.is_feature_enabled("dev-only") is False
    assert "dev-only" not in client.get_all_flags()
    client.close()


@responses.activate
def test_api_error_raises() -> None:
    client = _client([], status=500)
    with pytest.raises(FlagpoleAPIError):
        client.initialize()
    client.close()


@responses.activate
def test_context_manager() -> None:
    responses.add(responses.GET, _SDK_URL, body="[]", status=200)
    with FlagpoleClient("fp_test", environment=FlagpoleEnvironment.PRODUCTION, enable_realtime=False) as client:
        assert client.status["initialized"] is True


@responses.activate
def test_apply_flag_update_and_delete() -> None:
    client = _client([_flag("a")])
    client.initialize()

    client.apply_flag_update(FeatureFlag(id="9", name="live", is_enabled=True))
    assert client.is_feature_enabled("live") is True

    client.apply_flag_delete("a")
    assert "a" not in client.get_all_flags()
    client.apply_flag_delete("nope")  # no-op
    client.close()


@responses.activate
def test_refresh_rereads() -> None:
    responses.add(responses.GET, _SDK_URL, body=json.dumps([_flag("a")]), status=200)
    responses.add(
        responses.GET, _SDK_URL, body=json.dumps([_flag("a", enabled=False)]), status=200
    )
    client = FlagpoleClient(
        "fp_test", environment=FlagpoleEnvironment.PRODUCTION, enable_realtime=False
    )
    client.initialize()
    assert client.is_feature_enabled("a") is True

    client.refresh()
    assert client.is_feature_enabled("a") is False
    client.close()


def test_api_key_required() -> None:
    with pytest.raises(ValueError, match="api_key"):
        FlagpoleClient("")


@responses.activate
def test_targeting_rules_use_context() -> None:
    flag = _flag("tenant-beta")
    flag["conditions"] = {
        "operator": "AND",
        "conditions": [{"type": "user", "rules": {"tenantId": ["globex"]}}],
    }
    client = _client([flag])
    client.initialize()

    assert client.is_feature_enabled("tenant-beta", {"tenantId": "globex"}) is True
    assert client.is_feature_enabled("tenant-beta", {"tenantId": "initech"}) is False
    assert client.is_feature_enabled("tenant-beta") is False
    client.close()


def _scoped_client(payload: list[dict], header: str | None) -> FlagpoleClient:
    headers = {"X-Flagpole-Environment": header} if header is not None else {}
    responses.add(responses.GET, _SDK_URL, body=json.dumps(payload), headers=headers)
    return FlagpoleClient(
        "fp_test",
        environment=FlagpoleEnvironment.PRODUCTION,
        enable_realtime=False,
    )


@responses.activate
def test_key_environment_replaces_configured_filter() -> None:
    client = _scoped_client([_flag("sit-only", envs=["sit1"]), _flag("all")], "sit1")
    client.initialize()

    assert client.environments == ["sit1"]
    assert client.is_feature_enabled("sit-only") is True
    assert client.is_feature_enabled("all") is True
    client.close()


@responses.activate
def test_legacy_key_keeps_configured_filter() -> None:
    client = _scoped_client(
        [_flag("sit-only", envs=["sit1"]), _flag("dev-only", envs=["development"])], "*"
    )
    client.initialize()

    assert client.environments == ["development", "staging", "production"]
    assert client.is_feature_enabled("sit-only") is False
    assert client.is_feature_enabled("dev-only") is True
    client.close()


@responses.activate
def test_missing_header_keeps_configured_filter() -> None:
    client = _scoped_client([_flag("dev-only", envs=["development"])], None)
    client.initialize()

    assert client.environments == ["development", "staging", "production"]
    assert client.is_feature_enabled("dev-only") is True
    client.close()
