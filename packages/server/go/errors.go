package flagpole

import "fmt"

// APIError is returned when the Flagpole REST API responds with a non-2xx
// status.
type APIError struct {
	StatusCode int
	Body       string
}

func (e *APIError) Error() string {
	body := e.Body
	if len(body) > 200 {
		body = body[:200]
	}
	return fmt.Sprintf("flagpole: API returned %d: %s", e.StatusCode, body)
}
