# Flagpole (Kotlin)

Kotlin SDK for [Flagpole](https://useflagpole.dev) feature flags — coroutines,
`StateFlow`, and a `HttpURLConnection`-based core with no HTTP dependency. Runs on
the JVM and Android.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo (`packages/client/kotlin`). **Full documentation:**
<https://docs.useflagpole.dev/client/kotlin>

> **Updates are by polling, not streaming.** Unlike the React / React Native /
> Flutter SDKs, this client does not hold a WebSocket. `start()` fetches once,
> then re-fetches every `pollInterval` (default 30s). Lower the interval or call
> `refresh()` for faster propagation.

## Installation

```kotlin
// build.gradle.kts
dependencies {
    implementation("dev.useflagpole:flagpole:0.0.1")
}
```

### Requirements

- Kotlin 1.9+, JVM 11+ (or Android with AGP 4.2+ / `java.time` desugaring)
- `org.jetbrains.kotlinx:kotlinx-coroutines-core` (transitive)

## Quick start

```kotlin
import dev.useflagpole.FlagpoleClient
import dev.useflagpole.FlagpoleConfig

val client = FlagpoleClient(
    apiKey = "fp_live_your_api_key",
    config = FlagpoleConfig(
        environments = listOf("production"),
        fallbacks = mapOf("new-checkout" to false),
    ),
)

client.start()   // suspend — initial fetch, then polling

if (client.isEnabled("new-checkout")) {
    // ...
}

val flag = client.flag("new-checkout")   // FeatureFlag?
val all = client.allFlags()               // Map<String, FeatureFlag>

client.close()   // stop polling
```

## Jetpack Compose

`FlagpoleClient` exposes `StateFlow`s, so no Compose dependency is needed from the
SDK:

```kotlin
@Composable
fun Checkout(client: FlagpoleClient) {
    val enabled by client.featureFlagFlow("new-checkout").collectAsState(initial = false)
    if (enabled) NewCheckout() else LegacyCheckout()
}
```

Start the client once (e.g. in your `Application` or a DI singleton) and share it.

## Environments

`config.environments` filters which flags are loaded and evaluated (a flag with no
environments always applies). `config.environment` picks the backend host —
`PRODUCTION` (default), `STAGING`, or `DEVELOPMENT`.

| `FlagpoleEnvironment` | REST |
| --- | --- |
| `DEVELOPMENT` | `http://localhost:5000` |
| `STAGING` | `https://api.staging.useflagpole.dev` |
| `PRODUCTION` | `https://useflagpole-api.onrender.com` |

## Error handling

`isEnabled(...)` never throws — it returns the configured fallback (default
`false`). `start()` and `refresh()` throw a `FlagpoleException` on a failed fetch,
but the client stays usable and keeps polling.

```kotlin
try {
    client.start()
} catch (e: FlagpoleException.Api) {
    println("Flagpole rejected the request: ${e.statusCode}")
}
```

## Development

From `packages/client/kotlin` in the monorepo:

```bash
gradle assemble
gradle test
gradle ktlintCheck   # gradle ktlintFormat to fix
```

## License

MIT
