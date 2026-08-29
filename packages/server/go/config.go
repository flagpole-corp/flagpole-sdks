package flagpole

import "time"

// Environment selects which Flagpole backend the client talks to. It is
// distinct from the flag environments passed to [WithEnvironments], which
// filter which flags are loaded.
type Environment string

const (
	Development Environment = "development"
	Staging     Environment = "staging"
	Production  Environment = "production"
)

// Environments recognised by the backend's targeting rules. A flag with no
// environments always applies.
var Environments = []string{"development", "staging", "production"}

func (e Environment) apiURL() string {
	switch e {
	case Development:
		return "http://localhost:5000"
	case Staging:
		return "https://api.staging.useflagpole.dev"
	default:
		return "https://useflagpole-api.onrender.com"
	}
}

const (
	defaultPollInterval = 30 * time.Second
	defaultTimeout      = 10 * time.Second
)
