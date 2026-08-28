"""FastAPI example. Run: uvicorn examples.fastapi_app:app"""

from __future__ import annotations

from fastapi import Depends, FastAPI

from flagpole_sdk import FlagpoleClient
from flagpole_sdk.integrations.fastapi import FlagpoleDep

client = FlagpoleClient("fp_live_your_api_key", environments=["production"])
flagpole = FlagpoleDep(client)

app = FastAPI(on_startup=[client.initialize], on_shutdown=[client.close])


@app.get("/dashboard")
def dashboard(fp: FlagpoleClient = Depends(flagpole)) -> dict:
    return {"advanced": fp.is_feature_enabled("advanced-dashboard")}


@app.get("/new-ui")
def new_ui(on: bool = Depends(flagpole.flag("new-ui"))) -> dict:
    return {"new_ui": on}


@app.get("/beta", dependencies=[Depends(flagpole.require("beta-access"))])
def beta() -> dict:
    return {"ok": True}
