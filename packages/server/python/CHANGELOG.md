# Changelog

## 0.1.0 (2026-12-08)

- **Environment-scoped API keys.** When the API reports the key's environment
  (`X-Flagpole-Environment`), it replaces the `environments` option. New
  `client.environments` property.
- **Targeting rules are now evaluated.** `is_feature_enabled(name, context)` applies
  the flag's percentage, user (including the new `tenantId` list), time, geo and
  device conditions, following `spec/evaluation.md`. Before this, only on/off and
  environments were checked. Flags with targeting rules may now return `False`
  when called without the context those rules need.
- `evaluate_conditions()` and `fnv1a32()` are exported for testing.
- `tzdata` is installed on Windows for time-zone rules.

## 0.0.1

- Initial release.
- `FlagpoleClient` — REST fetch of the flag set, `python-socketio` background
  thread for `featureFlagUpdate` / `featureFlagDelete` / `featureFlags`,
  in-memory TTL cache, evaluation with environment targeting, context-manager
  support.
- Framework-agnostic `require_feature_flag` decorator.
- Optional integrations: `flagpole_sdk.integrations.{flask,fastapi,django}`
  behind the `flask` / `fastapi` / `django` extras.
