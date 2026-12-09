# Changelog

## 0.1.0

- **Environment-scoped API keys.** When the API reports the key's environment
  (`X-Flagpole-Environment`), it replaces the configured environments.
- First release on pub.dev.

## 0.0.1

- Initial release.
- `FlagpoleClient` — fetches flags over REST, keeps them current over a
  socket.io WebSocket, evaluates with environment targeting.
- `FlagpoleScope` — provides a client to the widget tree (owns its lifecycle,
  or wraps a caller-managed one via `FlagpoleScope.value`).
- `FeatureFlagBuilder`, `FeatureGate`, and a `BuildContext` extension
  (`context.isFeatureEnabled`, `context.flagpole`).
