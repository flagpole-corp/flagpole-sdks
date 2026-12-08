package flagpole

import (
	"context"
	"encoding/json"
	"os"
	"path/filepath"
	"testing"
	"time"
)

// loadVectors reads the shared cases in spec/evaluation-vectors.json.
func loadVectors(t *testing.T) map[string]any {
	t.Helper()
	raw, err := os.ReadFile(filepath.Join("..", "..", "..", "spec", "evaluation-vectors.json"))
	if err != nil {
		t.Fatalf("read vectors: %v", err)
	}
	var v map[string]any
	if err := json.Unmarshal(raw, &v); err != nil {
		t.Fatalf("parse vectors: %v", err)
	}
	return v
}

func TestFNV1a32Vectors(t *testing.T) {
	v := loadVectors(t)
	for _, raw := range v["fnv1a32"].([]any) {
		c := raw.(map[string]any)
		input := c["input"].(string)
		got := FNV1a32(input)
		if want, ok := c["expected"].(float64); ok && got != uint32(want) {
			t.Errorf("FNV1a32(%q) = %d, want %d", input, got, uint32(want))
		}
		if want, ok := c["expected_mod_10000"].(float64); ok && got%10000 != uint32(want) {
			t.Errorf("FNV1a32(%q) %% 10000 = %d, want %d", input, got%10000, uint32(want))
		}
	}
}

func TestEvaluateConditionsVectors(t *testing.T) {
	v := loadVectors(t)
	defaultNow, err := time.Parse(time.RFC3339, v["defaultNow"].(string))
	if err != nil {
		t.Fatalf("defaultNow: %v", err)
	}
	for _, raw := range v["cases"].([]any) {
		c := raw.(map[string]any)
		name := c["name"].(string)
		t.Run(name, func(t *testing.T) {
			now := defaultNow
			if s, ok := c["now"].(string); ok && s != "" {
				if now, err = time.Parse(time.RFC3339, s); err != nil {
					t.Fatalf("now: %v", err)
				}
			}
			flagName := "rollout"
			if s, ok := c["flag"].(string); ok && s != "" {
				flagName = s
			}
			conditions, _ := c["conditions"].(map[string]any)
			ctx := EvalContext{}
			if m, ok := c["context"].(map[string]any); ok {
				ctx = EvalContext(m)
			}
			want := c["expected"].(bool)
			if got := EvaluateConditions(flagName, conditions, ctx, now); got != want {
				t.Errorf("got %v, want %v", got, want)
			}
		})
	}
}

func TestEvaluateConditionsNilContext(t *testing.T) {
	conditions := map[string]any{
		"operator":   "AND",
		"conditions": []any{map[string]any{"type": "user", "rules": map[string]any{"tenantId": []any{"a"}}}},
	}
	if EvaluateConditions("f", conditions, nil, time.Now()) {
		t.Error("a tenant rule should not match a nil context")
	}
}

func TestIsEnabledForAppliesTenantRules(t *testing.T) {
	conditions := map[string]any{
		"operator":   "AND",
		"conditions": []any{map[string]any{"type": "user", "rules": map[string]any{"tenantId": []any{"globex"}}}},
	}
	flag := FeatureFlag{
		ID:         "1",
		Name:       "tenant-beta",
		IsEnabled:  true,
		Conditions: conditions,
	}
	c := newTestClient(t, []FeatureFlag{flag})
	if err := c.Start(context.Background()); err != nil {
		t.Fatalf("Start: %v", err)
	}

	if !c.IsEnabledFor("tenant-beta", EvalContext{"tenantId": "globex"}) {
		t.Error("globex should be enabled")
	}
	if c.IsEnabledFor("tenant-beta", EvalContext{"tenantId": "initech"}) {
		t.Error("initech should not be enabled")
	}
	if c.IsEnabled("tenant-beta") {
		t.Error("no context should not match a tenant rule")
	}
}
