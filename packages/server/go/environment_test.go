package flagpole

import (
	"context"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"reflect"
	"testing"
)

// startScoped serves flags with an optional X-Flagpole-Environment header.
func startScoped(t *testing.T, header string, flags []FeatureFlag) *Client {
	t.Helper()
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if header != "" {
			w.Header().Set(EnvironmentHeader, header)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(flags)
	}))
	t.Cleanup(srv.Close)

	c, err := NewClient("fp_test", WithHTTPClient(srv.Client()), WithPollInterval(0), withBaseURL(srv.URL))
	if err != nil {
		t.Fatalf("NewClient: %v", err)
	}
	t.Cleanup(func() { _ = c.Close() })
	if err := c.Start(context.Background()); err != nil {
		t.Fatalf("Start: %v", err)
	}
	return c
}

func TestKeyEnvironmentReplacesConfiguredFilter(t *testing.T) {
	c := startScoped(t, "sit1", []FeatureFlag{
		flag("sit-only", true, "sit1"),
		flag("everywhere", true),
	})

	if got := c.Environments(); !reflect.DeepEqual(got, []string{"sit1"}) {
		t.Errorf("Environments() = %v, want [sit1]", got)
	}
	if !c.IsEnabled("sit-only") {
		t.Error("sit-only should be enabled for a sit1 key")
	}
	if !c.IsEnabled("everywhere") {
		t.Error("a flag with no environments applies everywhere")
	}
}

func TestLegacyKeyKeepsConfiguredFilter(t *testing.T) {
	c := startScoped(t, "*", []FeatureFlag{
		flag("sit-only", true, "sit1"),
		flag("dev-only", true, "development"),
	})

	if got := c.Environments(); !reflect.DeepEqual(got, Environments) {
		t.Errorf("Environments() = %v, want %v", got, Environments)
	}
	if c.IsEnabled("sit-only") {
		t.Error("sit-only is outside the default filter")
	}
	if !c.IsEnabled("dev-only") {
		t.Error("dev-only should be enabled")
	}
}

func TestMissingHeaderKeepsConfiguredFilter(t *testing.T) {
	c := startScoped(t, "", []FeatureFlag{flag("dev-only", true, "development")})

	if !c.IsEnabled("dev-only") {
		t.Error("dev-only should be enabled")
	}
	if got := c.Environments(); !reflect.DeepEqual(got, Environments) {
		t.Errorf("Environments() = %v, want %v", got, Environments)
	}
}
