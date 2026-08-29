package flagpole_test

import (
	"context"
	"fmt"
	"log"
	"net/http"
	"time"

	flagpole "github.com/flagpole-corp/flagpole-sdks/packages/server/go"
)

func ExampleClient() {
	client, err := flagpole.NewClient(
		"fp_live_your_api_key",
		flagpole.WithEnvironments("production"),
		flagpole.WithPollInterval(15*time.Second),
		flagpole.WithFallbacks(map[string]bool{"new-checkout": false}),
	)
	if err != nil {
		log.Fatal(err)
	}
	if err := client.Start(context.Background()); err != nil {
		log.Fatal(err)
	}
	defer client.Close()

	if client.IsEnabled("new-checkout") {
		fmt.Println("new checkout is on")
	}
}

func ExampleClient_Middleware() {
	client, _ := flagpole.NewClient("fp_live_your_api_key")
	_ = client.Start(context.Background())
	defer client.Close()

	mux := http.NewServeMux()

	mux.Handle("/beta", client.RequireFlag("beta-access")(
		http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
			fmt.Fprintln(w, "beta")
		}),
	))

	mux.Handle("/dashboard", http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		c, _ := flagpole.FromContext(r.Context())
		fmt.Fprintf(w, "advanced=%v", c.IsEnabled("advanced-dashboard"))
	}))

	_ = http.ListenAndServe(":8080", client.Middleware(mux))
}
