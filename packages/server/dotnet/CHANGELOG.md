# Changelog

## 0.1.0 (2026-12-08)

- **Environment-scoped API keys.** When the API reports the key's environment
  (`X-Flagpole-Environment`), it replaces the `Environments` option.
- First release on nuget.org.

## 0.0.1

- Initial release.
- **Flagpole** — `FlagpoleClient`: polling-based flag loading (`PollInterval`,
  default 30s), environment targeting, configurable fallbacks, `IAsyncDisposable`.
  Zero dependencies (`HttpClient` + `System.Text.Json`).
- **Flagpole.AspNetCore** — `services.AddFlagpole(...)` (DI + hosted startup),
  `[RequireFeatureFlag]` MVC filter, `.RequireFeatureFlag("...")` minimal-API
  endpoint filter.
- Targets `net8.0`.
