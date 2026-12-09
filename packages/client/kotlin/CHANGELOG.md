# Changelog

## 0.1.0 (2026-12-09)

- **Environment-scoped API keys.** When the API reports the key's environment
  (`X-Flagpole-Environment`), it replaces the configured environments.
- First release on Maven Central, as `dev.useflagpole:flagpole`.

## 0.0.1

- Initial release.
- `FlagpoleClient` — polling-based flag loading (`pollInterval`, default 30s),
  environment targeting, configurable fallbacks.
- State exposed as `StateFlow` (`flags` / `isLoading` / `lastError` / `isStarted`)
  plus `featureFlagFlow(name)` for Compose `collectAsState`.
- `FeatureFlag` / `FlagpoleConfig` / `FlagpoleException` types.
- Zero third-party HTTP dependency (`HttpURLConnection`); kotlinx-coroutines and
  kotlinx-serialization only. JVM 17 target — usable from Android (AGP 8.1+).
