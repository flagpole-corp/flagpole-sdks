# Changelog

## 0.0.1

- Initial release.
- `FlagpoleClient` — polling-based flag loading (`pollInterval`, default 30s),
  environment targeting, configurable fallbacks, `AutoCloseable`.
- Servlet glue: `FlagpoleFilter` (attaches the client to the request),
  `RequireFlagFilter` (gates a path on a flag).
- Spring Boot: `@RequireFeatureFlag` + `FeatureFlagInterceptor`, and
  auto-configuration from `flagpole.*` properties.
- JDK `HttpClient` transport (no HTTP dependency); Jackson for JSON. Java 17.
