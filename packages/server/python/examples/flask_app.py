"""Flask example. Run: flask --app examples.flask_app run"""

from __future__ import annotations

from flask import Flask, g, jsonify

from flagpole_sdk import FlagpoleClient
from flagpole_sdk.integrations.flask import Flagpole
from flagpole_sdk.integrations.flask import require_feature_flag

app = Flask(__name__)
app.config["FLAGPOLE_API_KEY"] = "fp_live_your_api_key"
app.config["FLAGPOLE_ENVIRONMENTS"] = ["production"]

Flagpole(app)


@app.get("/beta")
@require_feature_flag("beta-access")
def beta() -> object:
    return jsonify(ok=True)


@app.get("/dashboard")
def dashboard() -> object:
    return jsonify(advanced=g.flagpole.is_feature_enabled("advanced-dashboard"))
