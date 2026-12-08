# Changelog

## 0.1.0 (2026-12-08)

- **Environment-scoped API keys.** When the API reports the key's environment
  (`X-Flagpole-Environment`), it replaces the configured environments.
- First release on Maven Central, as `dev.useflagpole:flagpole-java`.

## 0.0.1

- Initial release.
- `FlagpoleClient` — polling-based flag loading (`pollInterval`, default 30s),
  environment targeting, configurable fallbacks, `AutoCloseable`.
- Servlet glue: `FlagpoleFilter` (attaches the client to the request),
  `RequireFlagFilter` (gates a path on a flag).
- Spring Boot: `@RequireFeatureFlag` + `FeatureFlagInterceptor`, and
  auto-configuration from `flagpole.*` properties.
- JDK `HttpClient` transport (no HTTP dependency); Jackson for JSON. Java 17.
