// Package flagpole is the server-side Go SDK for Flagpole feature flags
// (https://useflagpole.dev).
//
// Unlike the other Flagpole SDKs, this one keeps flags current by polling the
// REST API on an interval (see [WithPollInterval]) rather than a real-time
// WebSocket. After [Client.Start], [Client.IsEnabled] is a lock-guarded
// in-memory lookup with no network I/O.
//
//	client, err := flagpole.NewClient(
//		"fp_live_your_api_key",
//		flagpole.WithEnvironments("production"),
//	)
//	if err != nil {
//		log.Fatal(err)
//	}
//	if err := client.Start(context.Background()); err != nil {
//		log.Fatal(err)
//	}
//	defer client.Close()
//
//	if client.IsEnabled("new-checkout") {
//		// ...
//	}
package flagpole
