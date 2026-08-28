from __future__ import annotations

import json

import pytest
import responses

from flagpole_sdk import (
    FeatureDisabledError,
    FlagpoleClient,
    FlagpoleEnvironment,
    require_feature_flag,
)

_SDK_URL = f"{FlagpoleEnvironment.PRODUCTION.api_url}/api/feature-flags/sdk"


def _client(flags: list[dict]) -> FlagpoleClient:
    responses.add(responses.GET, _SDK_URL, body=json.dumps(flags), status=200)
    client = FlagpoleClient(
        "fp_test", environment=FlagpoleEnvironment.PRODUCTION, enable_realtime=False
    )
    client.initialize()
    return client


@responses.activate
def test_agnostic_decorator_gates() -> None:
    client = _client([{"_id": "1", "name": "on", "isEnabled": True, "environments": []}])

    @require_feature_flag(client, "on")
    def go() -> str:
        return "ran"

    @require_feature_flag(client, "off")
    def blocked() -> str:
        return "ran"

    assert go() == "ran"
    with pytest.raises(FeatureDisabledError):
        blocked()

    @require_feature_flag(client, "off", on_disabled=lambda: "fallback")
    def with_fallback() -> str:
        return "ran"

    assert with_fallback() == "fallback"
    client.close()


@responses.activate
def test_flask_integration() -> None:
    flask = pytest.importorskip("flask")
    from flagpole_sdk.integrations.flask import Flagpole
    from flagpole_sdk.integrations.flask import require_feature_flag as flask_flag

    client = _client([{"_id": "1", "name": "beta", "isEnabled": True, "environments": []}])

    app = flask.Flask(__name__)
    Flagpole(app, client=client)

    @app.get("/beta")
    @flask_flag("beta")
    def beta() -> str:
        return "beta"

    @app.get("/hidden")
    @flask_flag("nope")
    def hidden() -> str:
        return "hidden"

    c = app.test_client()
    assert c.get("/beta").status_code == 200
    assert c.get("/hidden").status_code == 404
    client.close()


@responses.activate
def test_fastapi_integration() -> None:
    pytest.importorskip("fastapi")
    from fastapi import Depends, FastAPI
    from fastapi.testclient import TestClient

    from flagpole_sdk.integrations.fastapi import FlagpoleDep

    client = _client([{"_id": "1", "name": "on", "isEnabled": True, "environments": []}])
    flagpole = FlagpoleDep(client)

    app = FastAPI()

    @app.get("/flag")
    def flag(on: bool = Depends(flagpole.flag("on"))) -> dict:
        return {"on": on}

    @app.get("/gated", dependencies=[Depends(flagpole.require("off"))])
    def gated() -> dict:
        return {"ok": True}

    tc = TestClient(app)
    assert tc.get("/flag").json() == {"on": True}
    assert tc.get("/gated").status_code == 404
    client.close()
