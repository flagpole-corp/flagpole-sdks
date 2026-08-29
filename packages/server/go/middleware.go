package flagpole

import (
	"context"
	"net/http"
)

type ctxKey struct{}

// Middleware attaches the client to each request's context so downstream
// handlers can call [FromContext]. It is a standard net/http middleware and
// works with chi, gorilla/mux, and the stdlib mux.
//
//	mux.Handle("/", client.Middleware(handler))
func (c *Client) Middleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		ctx := context.WithValue(r.Context(), ctxKey{}, c)
		next.ServeHTTP(w, r.WithContext(ctx))
	})
}

// RequireFlag returns middleware that responds 404 (by default) unless name is
// enabled. Override the status with the optional argument.
//
//	mux.Handle("/beta", client.RequireFlag("beta-access")(betaHandler))
func (c *Client) RequireFlag(name string, status ...int) func(http.Handler) http.Handler {
	code := http.StatusNotFound
	if len(status) > 0 {
		code = status[0]
	}
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			if !c.IsEnabled(name) {
				http.Error(w, http.StatusText(code), code)
				return
			}
			next.ServeHTTP(w, r)
		})
	}
}

// FromContext returns the client attached by [Client.Middleware].
func FromContext(ctx context.Context) (*Client, bool) {
	c, ok := ctx.Value(ctxKey{}).(*Client)
	return c, ok
}
