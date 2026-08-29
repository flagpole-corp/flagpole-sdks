# Flagpole

Swift SDK for [Flagpole](https://useflagpole.dev) feature flags — one package for
iOS, macOS, tvOS, watchOS, and visionOS, with a SwiftUI-native API and a
zero-dependency core.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo (`packages/client/swift`). **Full documentation:**
<https://docs.useflagpole.dev/client/swift>

> **Updates are by polling, not streaming.** Unlike the React / React Native /
> Flutter SDKs, this client does not hold a WebSocket. `start()` fetches once,
> then re-fetches every `pollInterval` seconds (default 30) and whenever the app
> returns to the foreground. Lower the interval or call `refresh()` for faster
> propagation.

## Installation

### Swift Package Manager

```swift
// Package.swift
dependencies: [
    .package(url: "https://github.com/flagpole-corp/flagpole-sdks.git", from: "0.0.1")
]
```

Then add the product to your target:

```swift
.target(name: "MyApp", dependencies: [
    .product(name: "Flagpole", package: "flagpole-sdks")
])
```

In Xcode: **File ▸ Add Package Dependencies…** and paste the repo URL.

### Requirements

- Swift 5.9+
- iOS 15+ / macOS 12+ / tvOS 15+ / watchOS 8+ / visionOS 1+

## Quick start

### SwiftUI

```swift
import Flagpole
import SwiftUI

@main
struct MyApp: App {
    @StateObject private var flagpole = FlagpoleClient(
        apiKey: "fp_live_your_api_key",
        configuration: {
            var config = FlagpoleConfiguration()
            config.environments = ["production"]
            return config
        }()
    )

    var body: some Scene {
        WindowGroup {
            ContentView().flagpole(flagpole)   // injects + starts the client
        }
    }
}
```

Read flags anywhere below it:

```swift
struct ContentView: View {
    @EnvironmentObject private var flagpole: FlagpoleClient

    var body: some View {
        VStack {
            // Declarative gate
            FeatureGate("new-checkout") {
                NewCheckoutView()
            } fallback: {
                LegacyCheckoutView()
            }

            // Imperative check — the view re-renders when the flag changes
            if flagpole.isEnabled("promo-2026") {
                PromoBanner()
            }
        }
    }
}
```

### UIKit / plain Swift

```swift
let flagpole = FlagpoleClient(apiKey: "fp_live_your_api_key")
try await flagpole.start()

if flagpole.isEnabled("new-checkout") {
    // ...
}

let flag = flagpole.flag("new-checkout")     // full FeatureFlag?
let all = flagpole.allFlags                   // [String: FeatureFlag]

flagpole.stop()                               // on teardown
```

## Environments

`configuration.environments` filters which flags are loaded and evaluated (a flag
with no environments always applies). `configuration.environment` picks the
backend host — `.production` (default), `.staging`, or `.development`.

| `FlagpoleEnvironment` | REST |
| --- | --- |
| `.development` | `http://localhost:5000` |
| `.staging` | `https://api.staging.useflagpole.dev` |
| `.production` | `https://useflagpole-api.onrender.com` |

## Error handling

`isEnabled(_:)` never throws — it returns the configured fallback (default
`false`) for anything it can't resolve. `start()` and `refresh()` throw a
`FlagpoleError` on a failed fetch, but the client stays usable and keeps polling.

```swift
do {
    try await flagpole.start()
} catch FlagpoleError.api(let statusCode, _) {
    print("Flagpole unavailable: \(statusCode) — using fallbacks")
}
```

## Development

From `packages/client/swift` in the monorepo:

```bash
swift build
swift test
swift format lint --recursive Sources Tests Package.swift
```

The SwiftUI surface and the iOS/tvOS/watchOS slices only compile on macOS with
Xcode.

## License

MIT
