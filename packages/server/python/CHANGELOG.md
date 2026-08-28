# Changelog

## 0.0.1

- Initial release.
- `FlagpoleClient` — REST fetch of the flag set, `python-socketio` background
  thread for `featureFlagUpdate` / `featureFlagDelete` / `featureFlags`,
  in-memory TTL cache, evaluation with environment targeting, context-manager
  support.
- Framework-agnostic `require_feature_flag` decorator.
- Optional integrations: `flagpole_sdk.integrations.{flask,fastapi,django}`
  behind the `flask` / `fastapi` / `django` extras.
