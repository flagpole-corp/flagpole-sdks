# flagpole (Go)

Server-side Go SDK for [Flagpole](https://useflagpole.dev) feature flags —
environment targeting, `net/http` middleware, and a zero-dependency core.

Part of the [flagpole-sdks](https://github.com/flagpole-corp/flagpole-sdks)
monorepo. **Full documentation:** <https://docs.useflagpole.dev/server/go>

> **Updates are by polling, not streaming.** Unlike the other Flagpole SDKs this
> one refreshes flags on an interval (default 30s, see `WithPollInterval`) — a
> flag flip takes up to that long to take effect.

## Installation

```bash
go get github.com/flagpole-corp/flagpole-sdks/packages/server/go
```

```go
import flagpole "github.com/flagpole-corp/flagpole-sdks/packages/server/go"
```

Requires Go 1.21+.

## Quick start

```go
client, err := flagpole.NewClient(
	"fp_live_your_api_key",
	flagpole.WithEnvironments("production"),
	flagpole.WithPollInterval(15*time.Second),
	flagpole.WithFallbacks(map[string]bool{"new-checkout": false}),
)
if err != nil {
	log.Fatal(err)
}
if err := client.Start(context.Background()); err != nil {
	log.Fatal(err)
}
defer client.Close()

if client.IsEnabled("new-checkout") {
	// ...
}
```

`Start` blocks on the initial fetch (bounded by the context) and then polls in
the background. After that, `IsEnabled` does no network I/O.

## Targeting rules

Pass an `EvalContext` to apply the flag's targeting rules (tenants, users, email
domains, percentage rollouts, time windows, countries, devices):

```go
on := client.IsEnabledFor("new-checkout", flagpole.EvalContext{
	"tenantId": account.TenantID,
	"userId":   user.ID,
	"country":  "BR",
})
```

`IsEnabled(name)` is `IsEnabledFor(name, nil)`: a flag whose rules need a tenant
or user is off without context. Rules are evaluated locally against the cached
flags, the same way as the Node.js and Python SDKs.

## `net/http` middleware

```go
mux := http.NewServeMux()

// 404 unless the flag is on
mux.Handle("/beta", client.RequireFlag("beta-access")(betaHandler))

// attach the client to the request context
mux.Handle("/dashboard", http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
	c, _ := flagpole.FromContext(r.Context())
	fmt.Fprintf(w, "advanced=%v", c.IsEnabled("advanced-dashboard"))
}))

http.ListenAndServe(":8080", client.Middleware(mux))
```

Both work with chi, gorilla/mux, and the stdlib mux.

## API

| | |
| --- | --- |
| `NewClient(apiKey, ...Option)` | construct — no I/O |
| `client.Start(ctx)` | initial fetch + start polling |
| `client.IsEnabled(name)` | `bool` — fallback for unknown / disabled / non-matching |
| `client.IsEnabledFor(name, ctx)` | `bool` — same, applying targeting rules to `ctx` |
| `client.Flag(name)` | `(FeatureFlag, bool)` |
| `client.AllFlags()` | `map[string]FeatureFlag` (copy) |
| `client.Refresh(ctx)` | re-fetch now |
| `client.Close()` | stop the poller |
| `client.Middleware` / `client.RequireFlag` / `flagpole.FromContext` | `net/http` glue |

Options: `WithEnvironments`, `WithEnvironment`, `WithPollInterval`, `WithTimeout`,
`WithFallbacks`, `WithLogger` (`*slog.Logger`), `WithHTTPClient`.

## Development

From `packages/server/go` in the monorepo:

```bash
gofmt -l .
go vet ./...
go test ./...
```

## License

MIT
