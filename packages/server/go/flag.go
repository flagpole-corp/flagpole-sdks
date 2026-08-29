package flagpole

import "time"

// FeatureFlag is a single flag as returned by the Flagpole API.
type FeatureFlag struct {
	ID           string         `json:"_id"`
	Name         string         `json:"name"`
	Description  string         `json:"description"`
	IsEnabled    bool           `json:"isEnabled"`
	Project      string         `json:"project"`
	Organization string         `json:"organization"`
	Conditions   map[string]any `json:"conditions"`
	Environments []string       `json:"environments"`
	CreatedAt    time.Time      `json:"createdAt"`
	UpdatedAt    time.Time      `json:"updatedAt"`
}

// matchesEnv reports whether the flag targets any of the given environments. An
// empty flag environment list matches everything.
func (f FeatureFlag) matchesEnv(filter []string) bool {
	if len(f.Environments) == 0 {
		return true
	}
	for _, e := range f.Environments {
		for _, want := range filter {
			if e == want {
				return true
			}
		}
	}
	return false
}
