# Changelog

## Unreleased

- **Targeting rules are now evaluated.** New `Client.IsEnabledFor(name, EvalContext)`
  applies percentage, user (including the new `tenantId` list), time, geo and
  device conditions, following `spec/evaluation.md`. `IsEnabled(name)` now means
  `IsEnabledFor(name, nil)`, so flags with rules that need context return false
  where they used to return true.
- `EvaluateConditions` and `FNV1a32` are exported for testing.

## 0.0.1

- Initial release.
- `Client` — polling-based flag loading (`WithPollInterval`, default 30s),
  environment targeting, configurable fallbacks, zero-dependency core.
- `net/http` middleware: `Client.Middleware`, `Client.RequireFlag`,
  `flagpole.FromContext`.
