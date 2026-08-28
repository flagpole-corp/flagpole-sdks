# flagpole-sdk (Python)

Server-side Python SDK for [Flagpole](https://useflagpole.dev) feature flags —
real-time updates over WebSocket, an in-memory cache, environment targeting, and
optional Flask / FastAPI / Django helpers.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/server/python>

## Installation

```bash
pip install flagpole-sdk
pip install "flagpole-sdk[flask]"     # or [fastapi], [django]
```

Imports as `flagpole_sdk` (the name `flagpole` was taken on PyPI).

## Quick start

```python
from flagpole_sdk import FlagpoleClient

client = FlagpoleClient(
    "fp_live_your_api_key",
    environments=["production"],
    fallbacks={"new-checkout": False},
)
client.initialize()

if client.is_feature_enabled("new-checkout"):
    ...

client.close()
```

Or as a context manager:

```python
with FlagpoleClient("fp_live_your_api_key") as client:
    client.is_feature_enabled("new-checkout")
```

After `initialize()`, `is_feature_enabled` is a pure in-memory lookup — no I/O,
safe on hot paths and from async code. Live updates run on a background thread.

## Framework helpers

```python
# Flask
from flagpole_sdk.integrations.flask import Flagpole, require_feature_flag
Flagpole(app, client=client)

@app.get("/beta")
@require_feature_flag("beta-access")   # 404 when off
def beta(): ...

# FastAPI
from flagpole_sdk.integrations.fastapi import FlagpoleDep
flagpole = FlagpoleDep(client)

@app.get("/x")
def x(on: bool = Depends(flagpole.flag("new-ui"))): ...

# Django  (INSTALLED_APPS + MIDDLEWARE + FLAGPOLE_API_KEY in settings)
from flagpole_sdk.integrations.django import require_feature_flag
```

The framework-agnostic `require_feature_flag(client, "flag")` from `flagpole_sdk`
works with any callable.

## What's exported

`FlagpoleClient`, `FeatureFlag`, `FlagpoleEnvironment`, `require_feature_flag`,
`ENVIRONMENTS`, and the `FlagpoleError` / `FlagpoleAPIError` /
`FeatureDisabledError` exceptions.

## Development

From `packages/server/python` in the monorepo:

```bash
pip install -e ".[dev]"
ruff check . && ruff format --check .
mypy
pytest
```

## License

MIT
