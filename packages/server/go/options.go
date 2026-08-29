package flagpole

import (
	"io"
	"log/slog"
	"net/http"
	"time"
)

type config struct {
	environment  Environment
	envFilter    []string
	pollInterval time.Duration
	timeout      time.Duration
	fallbacks    map[string]bool
	logger       *slog.Logger
	httpClient   *http.Client

	// baseURL overrides the host derived from environment. Unexported; used by
	// tests via a white-box option.
	baseURL string
}

func (c config) apiBase() string {
	if c.baseURL != "" {
		return c.baseURL
	}
	return c.environment.apiURL()
}

func defaultConfig() config {
	return config{
		environment:  Production,
		envFilter:    append([]string(nil), Environments...),
		pollInterval: defaultPollInterval,
		timeout:      defaultTimeout,
		fallbacks:    map[string]bool{},
		logger:       slog.New(slog.NewTextHandler(io.Discard, nil)),
		httpClient:   &http.Client{},
	}
}

// Option configures a [Client].
type Option func(*config)

// WithEnvironment sets which Flagpole backend to talk to. Defaults to
// [Production].
func WithEnvironment(env Environment) Option {
	return func(c *config) { c.environment = env }
}

// WithEnvironments filters which flags are loaded and how targeting is
// evaluated. Defaults to all environments.
func WithEnvironments(envs ...string) Option {
	return func(c *config) {
		if len(envs) > 0 {
			c.envFilter = append([]string(nil), envs...)
		}
	}
}

// WithPollInterval sets how often the client re-fetches flags from the API.
// The default is 30s. A value <= 0 disables polling — the flag set is then
// only what [Client.Start] loaded plus any manual [Client.Refresh].
func WithPollInterval(d time.Duration) Option {
	return func(c *config) { c.pollInterval = d }
}

// WithTimeout bounds each REST request. Defaults to 10s.
func WithTimeout(d time.Duration) Option {
	return func(c *config) {
		if d > 0 {
			c.timeout = d
		}
	}
}

// WithFallbacks sets the value returned by [Client.IsEnabled] for a flag that
// is not loaded.
func WithFallbacks(m map[string]bool) Option {
	return func(c *config) {
		c.fallbacks = make(map[string]bool, len(m))
		for k, v := range m {
			c.fallbacks[k] = v
		}
	}
}

// WithLogger sets where the SDK logs. By default it discards everything.
func WithLogger(l *slog.Logger) Option {
	return func(c *config) {
		if l != nil {
			c.logger = l
		}
	}
}

// WithHTTPClient supplies the [http.Client] used for REST calls.
func WithHTTPClient(h *http.Client) Option {
	return func(c *config) {
		if h != nil {
			c.httpClient = h
		}
	}
}
