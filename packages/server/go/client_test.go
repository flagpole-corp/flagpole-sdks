package flagpole

import (
	"context"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"testing"
)

func newTestClient(t *testing.T, flags []FeatureFlag, opts ...Option) *Client {
	t.Helper()
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Header.Get("x-api-key") == "" {
			http.Error(w, "missing key", http.StatusUnauthorized)
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(flags)
	}))
	t.Cleanup(srv.Close)

	base := []Option{
		WithHTTPClient(srv.Client()),
		WithPollInterval(0),
		withBaseURL(srv.URL),
	}
	c, err := NewClient("fp_test", append(base, opts...)...)
	if err != nil {
		t.Fatalf("NewClient: %v", err)
	}
	t.Cleanup(func() { _ = c.Close() })
	return c
}

// withBaseURL is a test-only option that overrides the resolved API host.
func withBaseURL(u string) Option {
	return func(c *config) { c.baseURL = u }
}

func flag(name string, enabled bool, envs ...string) FeatureFlag {
	return FeatureFlag{ID: name, Name: name, IsEnabled: enabled, Environments: envs}
}

func TestStartLoadsFlags(t *testing.T) {
	c := newTestClient(t, []FeatureFlag{flag("a", true)})
	if err := c.Start(context.Background()); err != nil {
		t.Fatalf("Start: %v", err)
	}
	if !c.Started() {
		t.Fatal("Started() = false")
	}
	if !c.IsEnabled("a") {
		t.Fatal("IsEnabled(a) = false")
	}
	if _, ok := c.Flag("a"); !ok {
		t.Fatal("Flag(a) not found")
	}
}

func TestUnknownFlagUsesFallback(t *testing.T) {
	c := newTestClient(t, nil, WithFallbacks(map[string]bool{"maybe": true}))
	if err := c.Start(context.Background()); err != nil {
		t.Fatalf("Start: %v", err)
	}
	if c.IsEnabled("missing") {
		t.Fatal("IsEnabled(missing) = true")
	}
	if !c.IsEnabled("maybe") {
		t.Fatal("IsEnabled(maybe) = false")
	}
}

func TestDisabledFlagIsFalse(t *testing.T) {
	c := newTestClient(t, []FeatureFlag{flag("a", false)})
	_ = c.Start(context.Background())
	if _, ok := c.Flag("a"); !ok {
		t.Fatal("Flag(a) not found")
	}
	if c.IsEnabled("a") {
		t.Fatal("IsEnabled(a) = true")
	}
}

func TestEnvironmentTargeting(t *testing.T) {
	c := newTestClient(t,
		[]FeatureFlag{flag("prod", true, "production"), flag("dev", true, "development")},
		WithEnvironments("production"),
	)
	_ = c.Start(context.Background())
	if !c.IsEnabled("prod") {
		t.Fatal("IsEnabled(prod) = false")
	}
	if c.IsEnabled("dev") {
		t.Fatal("IsEnabled(dev) = true")
	}
	if _, ok := c.AllFlags()["dev"]; ok {
		t.Fatal("dev flag should be filtered out")
	}
}

func TestAPIError(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		http.Error(w, "boom", http.StatusInternalServerError)
	}))
	defer srv.Close()

	c, _ := NewClient("fp_test",
		WithHTTPClient(srv.Client()), WithPollInterval(0), withBaseURL(srv.URL))
	defer c.Close()

	err := c.Start(context.Background())
	var apiErr *APIError
	if !errors.As(err, &apiErr) {
		t.Fatalf("want *APIError, got %v", err)
	}
	if apiErr.StatusCode != http.StatusInternalServerError {
		t.Fatalf("StatusCode = %d", apiErr.StatusCode)
	}
}

func TestRefresh(t *testing.T) {
	state := []FeatureFlag{flag("a", true)}
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		_ = json.NewEncoder(w).Encode(state)
	}))
	defer srv.Close()

	c, _ := NewClient("fp_test",
		WithHTTPClient(srv.Client()), WithPollInterval(0), withBaseURL(srv.URL))
	defer c.Close()

	_ = c.Start(context.Background())
	if !c.IsEnabled("a") {
		t.Fatal("IsEnabled(a) = false")
	}

	state = []FeatureFlag{flag("a", false)}
	if err := c.Refresh(context.Background()); err != nil {
		t.Fatalf("Refresh: %v", err)
	}
	if c.IsEnabled("a") {
		t.Fatal("IsEnabled(a) still true after refresh")
	}
}

func TestNewClientRequiresAPIKey(t *testing.T) {
	if _, err := NewClient(""); err == nil {
		t.Fatal("want error for empty apiKey")
	}
}
