# flagpole

Flutter SDK for [Flagpole](https://useflagpole.dev) feature flags — real-time
flag updates over WebSocket, environment targeting, and widgets for conditional
UI.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo (the only Dart package there). **Full documentation:**
<https://docs.useflagpole.dev/client/flutter>

## Installation

```yaml
dependencies:
  flagpole: ^0.0.1
```

```bash
flutter pub add flagpole
```

## Quick start

Wrap your app in a `FlagpoleScope`:

```dart
import 'package:flagpole/flagpole.dart';

void main() {
  runApp(
    FlagpoleScope(
      apiKey: 'fp_live_your_api_key',
      environments: const ['production'],
      child: const MyApp(),
    ),
  );
}
```

Read flags anywhere below it:

```dart
// Rebuilds when the flag changes
FeatureFlagBuilder(
  flag: 'new-checkout',
  builder: (context, isEnabled, _) =>
      isEnabled ? const NewCheckout() : const LegacyCheckout(),
);

// Show a widget only when a flag is on
const FeatureGate(
  flag: 'beta-banner',
  child: BetaBanner(),
);

// Imperative check (also rebuilds the calling widget)
if (context.isFeatureEnabled('promo-2026')) {
  // …
}
```

Loading and error state come from the client:

```dart
final flagpole = context.flagpole; // the FlagpoleClient

ListenableBuilder(
  listenable: flagpole,
  builder: (context, _) {
    if (flagpole.isLoading) return const CircularProgressIndicator();
    if (flagpole.error != null) return Text('${flagpole.error}');
    return HomeContent();
  },
);
```

## Using the client directly

`FlagpoleScope` owns a `FlagpoleClient` for you, but you can create and manage one
yourself (e.g. for background work or with your own state management) and share it
with `FlagpoleScope.value`:

```dart
final flagpole = FlagpoleClient(apiKey: 'fp_live_your_api_key');
await flagpole.initialize();

flagpole.isEnabled('new-checkout');
flagpole.flag('new-checkout')?.conditions;

// later
flagpole.dispose();
```

## Environments

`environments:` filters which flags are loaded (a flag with no environments
always applies). The backend host is chosen by `environment:` — it defaults to
`FlagpoleEnvironment.production` in release builds and
`FlagpoleEnvironment.development` otherwise.

## What's exported

`FlagpoleScope`, `FlagpoleClient`, `FeatureFlagBuilder`, `FeatureGate`, the
`FlagpoleContext` extension on `BuildContext`, and the `FeatureFlag` /
`FlagpoleEnvironment` / `FlagpoleApiException` types.

## Development

From `packages/client/flutter` in the monorepo:

```bash
flutter pub get
dart format .
flutter analyze
flutter test
```

## License

MIT
