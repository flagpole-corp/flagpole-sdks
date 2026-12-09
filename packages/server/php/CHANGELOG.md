# Changelog

## 0.1.0

- Initial release.
- `FlagpoleClient` — cache-backed flag loading (`cacheTtl`, default 30s),
  environment targeting, configurable fallbacks. Zero Composer dependencies for
  the core (cURL + `ext-json`; a PSR-16 cache is optional but recommended).
- Laravel: `FlagpoleServiceProvider` (auto-discovered), `Flagpole` facade,
  `@feature` Blade directive, `feature:` route middleware, publishable config.
- Requires PHP 8.2+.
