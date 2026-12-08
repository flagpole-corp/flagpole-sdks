package flagpole

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"sync"
	"time"
)

// EnvironmentHeader is the response header naming the API key's environment
// (spec/evaluation.md, "The client's environment").
const EnvironmentHeader = "X-Flagpole-Environment"

// Client loads feature flags from Flagpole and keeps them current by polling.
//
// The zero value is not usable; create one with [NewClient]. A Client is safe
// for concurrent use. Call [Client.Close] when you are done with it.
type Client struct {
	apiKey string
	cfg    config

	mu        sync.RWMutex
	flags     map[string]FeatureFlag
	started   bool
	serverEnv string // from X-Flagpole-Environment; replaces cfg.envFilter when set

	done      chan struct{}
	closeOnce sync.Once
	wg        sync.WaitGroup
}

// NewClient creates a Client. It does not perform any network I/O; call
// [Client.Start] to load flags and begin polling.
func NewClient(apiKey string, opts ...Option) (*Client, error) {
	if apiKey == "" {
		return nil, errors.New("flagpole: apiKey is required")
	}
	cfg := defaultConfig()
	for _, opt := range opts {
		opt(&cfg)
	}
	return &Client{
		apiKey: apiKey,
		cfg:    cfg,
		flags:  map[string]FeatureFlag{},
		done:   make(chan struct{}),
	}, nil
}

// Start fetches the initial flag set (bounded by ctx) and, unless polling is
// disabled, launches the background poller. Calling Start again re-fetches.
func (c *Client) Start(ctx context.Context) error {
	if err := c.fetch(ctx); err != nil {
		return err
	}

	c.mu.Lock()
	first := !c.started
	c.started = true
	c.mu.Unlock()

	if first && c.cfg.pollInterval > 0 {
		c.wg.Add(1)
		go c.pollLoop()
	}
	return nil
}

// Refresh re-fetches every flag over REST immediately.
func (c *Client) Refresh(ctx context.Context) error {
	return c.fetch(ctx)
}

// Close stops the poller and waits for it to exit. It is safe to call more
// than once.
func (c *Client) Close() error {
	c.closeOnce.Do(func() { close(c.done) })
	c.wg.Wait()
	return nil
}

// IsEnabled reports whether name is on for this client's environments, with an
// empty evaluation context. It is IsEnabledFor(name, nil): a flag whose
// targeting rules need context (a tenant, a user, a country) is off.
func (c *Client) IsEnabled(name string) bool {
	return c.IsEnabledFor(name, nil)
}

// IsEnabledFor reports whether name is on for ctx. The flag must be on, target
// one of this client's environments, and match its targeting rules (see
// spec/evaluation.md). It returns the configured fallback (default false) for
// an unknown flag.
//
//	client.IsEnabledFor("new-checkout", flagpole.EvalContext{"tenantId": "globex", "userId": u.ID})
func (c *Client) IsEnabledFor(name string, ctx EvalContext) bool {
	flag, ok := c.Flag(name)
	if !ok {
		return c.cfg.fallbacks[name]
	}
	if !flag.IsEnabled || !flag.matchesEnv(c.Environments()) {
		return false
	}
	return EvaluateConditions(flag.Name, flag.Conditions, ctx, time.Now())
}

// Environments returns the environments this client evaluates for: the API
// key's environment when the server reports one (X-Flagpole-Environment),
// otherwise the configured [WithEnvironments] list.
func (c *Client) Environments() []string {
	c.mu.RLock()
	defer c.mu.RUnlock()
	return c.environmentsLocked()
}

func (c *Client) environmentsLocked() []string {
	if c.serverEnv != "" {
		return []string{c.serverEnv}
	}
	return append([]string(nil), c.cfg.envFilter...)
}

// scopedEnvironment reads X-Flagpole-Environment: an environment key, or ""
// for "*" (legacy project-wide key) and older APIs without the header.
func scopedEnvironment(h http.Header) string {
	v := strings.TrimSpace(h.Get(EnvironmentHeader))
	if v == "*" {
		return ""
	}
	return v
}

// Flag returns the full flag and whether it was found.
func (c *Client) Flag(name string) (FeatureFlag, bool) {
	c.mu.RLock()
	defer c.mu.RUnlock()
	flag, ok := c.flags[name]
	return flag, ok
}

// AllFlags returns a copy of every loaded flag, keyed by name.
func (c *Client) AllFlags() map[string]FeatureFlag {
	c.mu.RLock()
	defer c.mu.RUnlock()
	out := make(map[string]FeatureFlag, len(c.flags))
	for k, v := range c.flags {
		out[k] = v
	}
	return out
}

// Started reports whether [Client.Start] has completed at least once.
func (c *Client) Started() bool {
	c.mu.RLock()
	defer c.mu.RUnlock()
	return c.started
}

func (c *Client) pollLoop() {
	defer c.wg.Done()
	t := time.NewTicker(c.cfg.pollInterval)
	defer t.Stop()
	for {
		select {
		case <-c.done:
			return
		case <-t.C:
			ctx, cancel := context.WithTimeout(context.Background(), c.cfg.timeout)
			if err := c.fetch(ctx); err != nil {
				c.cfg.logger.Warn("flagpole: poll failed", "err", err)
			}
			cancel()
		}
	}
}

func (c *Client) fetch(ctx context.Context) error {
	endpoint := c.cfg.apiBase() + "/api/feature-flags/sdk"
	q := url.Values{"environments": {strings.Join(c.cfg.envFilter, ",")}}

	req, err := http.NewRequestWithContext(
		ctx, http.MethodGet, endpoint+"?"+q.Encode(), nil,
	)
	if err != nil {
		return fmt.Errorf("flagpole: build request: %w", err)
	}
	req.Header.Set("x-api-key", c.apiKey)
	req.Header.Set("Accept", "application/json")

	resp, err := c.cfg.httpClient.Do(req)
	if err != nil {
		return fmt.Errorf("flagpole: fetch flags: %w", err)
	}
	defer resp.Body.Close()

	body, err := io.ReadAll(io.LimitReader(resp.Body, 5<<20))
	if err != nil {
		return fmt.Errorf("flagpole: read response: %w", err)
	}
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return &APIError{StatusCode: resp.StatusCode, Body: string(body)}
	}

	var list []FeatureFlag
	if err := json.Unmarshal(body, &list); err != nil {
		return fmt.Errorf("flagpole: decode flags: %w", err)
	}

	scoped := scopedEnvironment(resp.Header)
	filter := c.cfg.envFilter
	if scoped != "" {
		filter = []string{scoped}
	}

	next := make(map[string]FeatureFlag, len(list))
	for _, f := range list {
		if f.matchesEnv(filter) {
			next[f.Name] = f
		}
	}

	c.mu.Lock()
	if scoped != "" && scoped != c.serverEnv {
		c.cfg.logger.Debug("flagpole: API key is scoped to one environment; it replaces WithEnvironments", "environment", scoped)
	}
	c.serverEnv = scoped
	c.flags = next
	c.mu.Unlock()

	c.cfg.logger.Debug("flagpole: loaded flags", "count", len(next))
	return nil
}
