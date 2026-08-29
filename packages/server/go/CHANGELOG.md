# Changelog

## 0.0.1

- Initial release.
- `Client` — polling-based flag loading (`WithPollInterval`, default 30s),
  environment targeting, configurable fallbacks, zero-dependency core.
- `net/http` middleware: `Client.Middleware`, `Client.RequireFlag`,
  `flagpole.FromContext`.
