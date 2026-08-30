# Flagpole (.NET)

Server-side .NET SDK for [Flagpole](https://useflagpole.dev) feature flags — a
polling client on `HttpClient` (zero dependencies), plus an ASP.NET Core
integration package.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo (`packages/server/dotnet`). **Full documentation:**
<https://docs.useflagpole.dev/server/dotnet>

> **Updates are by polling, not streaming.** Unlike the Node SDK, this client does
> not hold a WebSocket. `StartAsync()` fetches once, then re-fetches every
> `PollInterval` (default 30s). Lower the interval or call `RefreshAsync()` for
> faster propagation.

## Packages

| Package | |
| --- | --- |
| `Flagpole` | the core client — usable from any .NET app |
| `Flagpole.AspNetCore` | DI registration, hosted startup, `[RequireFeatureFlag]` |

```bash
dotnet add package Flagpole.AspNetCore
```

### Requirements

- .NET 8+

## Quick start (plain)

```csharp
using Flagpole;

await using var client = new FlagpoleClient(new FlagpoleOptions
{
    ApiKey = "fp_live_your_api_key",
    Environments = ["production"],
    Fallbacks = { ["new-checkout"] = false },
});

await client.StartAsync();

if (client.IsEnabled("new-checkout"))
{
    // ...
}
```

`IsEnabled` is a lock-free in-memory read. `StartAsync` / `RefreshAsync` throw a
`FlagpoleException` on a failed fetch, but the client stays usable and keeps
polling.

## ASP.NET Core

```csharp
builder.Services.AddFlagpole(builder.Configuration.GetSection("Flagpole"));
```

```json
{
  "Flagpole": {
    "ApiKey": "fp_live_your_api_key",
    "Environments": ["production"],
    "PollInterval": "00:00:30",
    "Fallbacks": { "new-checkout": false }
  }
}
```

Inject `FlagpoleClient` anywhere:

```csharp
app.MapGet("/checkout", (FlagpoleClient flagpole) =>
    flagpole.IsEnabled("new-checkout") ? "new" : "legacy");

// minimal API — 404 unless the flag is on
app.MapGet("/beta", () => "welcome").RequireFeatureFlag("beta-access");
```

```csharp
// MVC / controllers
[HttpGet("/beta")]
[RequireFeatureFlag("beta-access")]          // 404 when off
public IActionResult Beta() => Ok("welcome");
```

The hosted service calls `StartAsync` at boot; a failed first fetch just logs a
warning and the app still starts.

## Development

From `packages/server/dotnet` in the monorepo:

```bash
dotnet build
dotnet test
dotnet format --verify-no-changes   # dotnet format to fix
```

## License

MIT
