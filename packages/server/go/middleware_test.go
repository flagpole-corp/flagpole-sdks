package flagpole

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestMiddlewareAttachesClient(t *testing.T) {
	c := newTestClient(t, []FeatureFlag{flag("a", true)})
	_ = c.Start(context.Background())

	var got *Client
	h := c.Middleware(http.HandlerFunc(func(_ http.ResponseWriter, r *http.Request) {
		got, _ = FromContext(r.Context())
	}))

	h.ServeHTTP(httptest.NewRecorder(), httptest.NewRequest(http.MethodGet, "/", nil))

	if got != c {
		t.Fatal("client not found in request context")
	}
}

func TestRequireFlag(t *testing.T) {
	c := newTestClient(t, []FeatureFlag{flag("on", true)})
	_ = c.Start(context.Background())

	ok := http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		w.WriteHeader(http.StatusOK)
	})

	for _, tc := range []struct {
		flag string
		want int
	}{
		{"on", http.StatusOK},
		{"off", http.StatusNotFound},
	} {
		rec := httptest.NewRecorder()
		c.RequireFlag(tc.flag)(ok).ServeHTTP(
			rec, httptest.NewRequest(http.MethodGet, "/", nil),
		)
		if rec.Code != tc.want {
			t.Errorf("RequireFlag(%q): status = %d, want %d", tc.flag, rec.Code, tc.want)
		}
	}
}
