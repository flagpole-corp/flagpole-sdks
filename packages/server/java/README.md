# Flagpole (Java)

Server-side Java SDK for [Flagpole](https://useflagpole.dev) feature flags — a
polling client on the JDK `HttpClient` (no HTTP dependency), with Servlet and
Spring Boot glue.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo (`packages/server/java`). **Full documentation:**
<https://docs.useflagpole.dev/server/java>

> **Updates are by polling, not streaming.** Unlike the Node SDK, this client does
> not hold a WebSocket. `start()` fetches once, then re-fetches every
> `pollInterval` (default 30s). Lower the interval or call `refresh()` for faster
> propagation.

## Installation

```kotlin
// build.gradle.kts
dependencies {
    implementation("dev.useflagpole:flagpole-java:0.0.1")
}
```

```xml
<dependency>
  <groupId>dev.useflagpole</groupId>
  <artifactId>flagpole-java</artifactId>
  <version>0.0.1</version>
</dependency>
```

### Requirements

- Java 17+
- `com.fasterxml.jackson.core:jackson-databind` (transitive)

## Quick start

```java
import dev.useflagpole.FlagpoleClient;
import dev.useflagpole.FlagpoleConfig;
import java.util.List;

FlagpoleClient client = new FlagpoleClient(
    "fp_live_your_api_key",
    FlagpoleConfig.builder()
        .environments(List.of("production"))
        .fallback("new-checkout", false)
        .build());

client.start();

if (client.isEnabled("new-checkout")) {
    // ...
}

client.close();   // or use try-with-resources — it is AutoCloseable
```

`isEnabled(...)` is a lock-free in-memory read. `start()` / `refresh()` throw an
unchecked `FlagpoleException` on a failed fetch, but the client stays usable and
keeps polling.

## Spring Boot

Add the dependency and set your key — auto-configuration does the rest:

```yaml
flagpole:
  api-key: fp_live_your_api_key
  environments: [production]
  poll-interval: 30s
  fallbacks:
    new-checkout: false
```

```java
@RestController
class CheckoutController {

  private final FlagpoleClient flagpole;   // the auto-configured bean

  CheckoutController(FlagpoleClient flagpole) {
    this.flagpole = flagpole;
  }

  @GetMapping("/checkout")
  String checkout() {
    return flagpole.isEnabled("new-checkout") ? "new" : "legacy";
  }

  @GetMapping("/beta")
  @RequireFeatureFlag("beta-access")   // 404 when the flag is off
  String beta() {
    return "welcome";
  }
}
```

The auto-configuration also registers a `FlagpoleFilter`, so non-Spring-MVC code
can read `FlagpoleFilter.fromRequest(request)`.

## Plain Servlet

```java
FlagpoleClient client = new FlagpoleClient("fp_live_your_api_key");
client.start();

context.addFilter("flagpole", new FlagpoleFilter(client)).addMappingForUrlPatterns(null, false, "/*");
context.addFilter("beta-gate", new RequireFlagFilter(client, "beta-access"))
    .addMappingForUrlPatterns(null, false, "/beta/*");
```

## Environments

`environments` filters which flags are loaded and evaluated (a flag with no
environments always applies). `environment` picks the backend host — `PRODUCTION`
(default), `STAGING`, or `DEVELOPMENT`.

## Development

From `packages/server/java` in the monorepo:

```bash
gradle assemble
gradle test
gradle spotlessCheck   # gradle spotlessApply to fix
```

## License

MIT
