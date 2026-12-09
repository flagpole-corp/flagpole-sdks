# Changelog

## 0.1.0

- Initial release.
- `FlagpoleClient` — polling-based flag loading (`pollInterval`, default 30s),
  environment targeting, configurable fallbacks, `ObservableObject` for SwiftUI.
- Foreground refresh on iOS / tvOS / visionOS.
- SwiftUI `FeatureGate` view and the `.flagpole(_:)` view modifier.
- `FeatureFlag` / `JSONValue` value types, zero third-party dependencies.
