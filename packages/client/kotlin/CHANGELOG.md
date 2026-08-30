# Changelog

## 0.0.1

- Initial release.
- `FlagpoleClient` — polling-based flag loading (`pollInterval`, default 30s),
  environment targeting, configurable fallbacks.
- State exposed as `StateFlow` (`flags` / `isLoading` / `lastError` / `isStarted`)
  plus `featureFlagFlow(name)` for Compose `collectAsState`.
- `FeatureFlag` / `FlagpoleConfig` / `FlagpoleException` types.
- Zero third-party HTTP dependency (`HttpURLConnection`); kotlinx-coroutines and
  kotlinx-serialization only. Java 11 bytecode — usable from Android and the JVM.
