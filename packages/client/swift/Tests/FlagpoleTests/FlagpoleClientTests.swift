import XCTest

@testable import Flagpole

@MainActor
final class FlagpoleClientTests: XCTestCase {
    private func makeClient(
        transport: StubTransport,
        configure: (inout FlagpoleConfiguration) -> Void = { _ in }
    ) -> FlagpoleClient {
        var config = FlagpoleConfiguration()
        config.pollInterval = 0  // no background polling in unit tests
        config.refreshOnForeground = false
        config.baseURLOverride = URL(string: "https://example.test")!
        configure(&config)
        return FlagpoleClient(apiKey: "test-key", configuration: config, transport: transport)
    }

    private let sampleFlags = """
        [
          {
            "_id": "1",
            "name": "new-checkout",
            "description": "the redesign",
            "isEnabled": true,
            "environments": [],
            "conditions": {},
            "createdAt": "2026-01-02T03:04:05.678Z",
            "updatedAt": "2026-01-02T03:04:05.678Z"
          },
          {
            "_id": "2",
            "name": "legacy-banner",
            "isEnabled": false,
            "environments": []
          },
          {
            "_id": "3",
            "name": "staging-only",
            "isEnabled": true,
            "environments": ["staging"]
          }
        ]
        """

    func testStartLoadsEnabledFlags() async throws {
        let client = makeClient(transport: StubTransport(json: sampleFlags))
        try await client.start()

        XCTAssertTrue(client.isStarted)
        XCTAssertTrue(client.isEnabled("new-checkout"))
        XCTAssertEqual(client.flag("new-checkout")?.id, "1")
        XCTAssertNotNil(client.flag("new-checkout")?.createdAt)
    }

    func testDisabledFlagIsFalse() async throws {
        let client = makeClient(transport: StubTransport(json: sampleFlags))
        try await client.start()
        XCTAssertFalse(client.isEnabled("legacy-banner"))
    }

    func testUnknownFlagUsesFallback() async throws {
        let client = makeClient(transport: StubTransport(json: sampleFlags)) { config in
            config.fallbacks = ["missing": true]
        }
        try await client.start()

        XCTAssertTrue(client.isEnabled("missing"))
        XCTAssertFalse(client.isEnabled("also-missing"))
    }

    func testEnvironmentTargeting() async throws {
        let productionClient = makeClient(transport: StubTransport(json: sampleFlags)) { config in
            config.environments = ["production"]
        }
        try await productionClient.start()
        XCTAssertFalse(productionClient.isEnabled("staging-only"))
        XCTAssertNil(productionClient.flag("staging-only"))

        let stagingClient = makeClient(transport: StubTransport(json: sampleFlags)) { config in
            config.environments = ["staging"]
        }
        try await stagingClient.start()
        XCTAssertTrue(stagingClient.isEnabled("staging-only"))
        // A flag with no environments still applies under any filter.
        XCTAssertTrue(stagingClient.isEnabled("new-checkout"))
    }

    func testStartThrowsOnAPIError() async throws {
        let client = makeClient(transport: StubTransport(status: 401, json: "unauthorized"))

        do {
            try await client.start()
            XCTFail("expected start() to throw")
        } catch FlagpoleError.api(let statusCode, let body) {
            XCTAssertEqual(statusCode, 401)
            XCTAssertEqual(body, "unauthorized")
        }

        // Still usable — reads fall back.
        XCTAssertFalse(client.isEnabled("new-checkout"))
        XCTAssertEqual(client.lastError, .api(statusCode: 401, body: "unauthorized"))
    }

    func testRefreshPicksUpChanges() async throws {
        let transport = StubTransport(json: sampleFlags)
        let client = makeClient(transport: transport)
        try await client.start()
        XCTAssertTrue(client.isEnabled("new-checkout"))

        let flipped = """
            [{ "_id": "1", "name": "new-checkout", "isEnabled": false, "environments": [] }]
            """
        transport.handler = { _ in (200, Data(flipped.utf8)) }
        try await client.refresh()
        XCTAssertFalse(client.isEnabled("new-checkout"))
    }

    func testSendsAPIKeyHeaderAndEnvironmentsQuery() async throws {
        let transport = StubTransport(json: "[]")
        let client = makeClient(transport: transport) { config in
            config.environments = ["production", "staging"]
        }
        try await client.start()

        let request = try XCTUnwrap(transport.requests.first)
        XCTAssertEqual(request.value(forHTTPHeaderField: "x-api-key"), "test-key")

        let url = try XCTUnwrap(request.url)
        XCTAssertEqual(url.path, "/api/feature-flags/sdk")

        let components = try XCTUnwrap(URLComponents(url: url, resolvingAgainstBaseURL: false))
        let environments = components.queryItems?.first { $0.name == "environments" }?.value
        XCTAssertEqual(environments, "production,staging")
    }

    func testStopEndsPollingAndUnsetsStarted() async throws {
        let client = makeClient(transport: StubTransport(json: sampleFlags))
        try await client.start()
        client.stop()
        XCTAssertFalse(client.isStarted)
    }

    private let scopedFlags = """
        [
          { "_id": "1", "name": "sit-only", "isEnabled": true, "environments": ["sit1"] },
          { "_id": "2", "name": "prod-only", "isEnabled": true, "environments": ["production"] }
        ]
        """

    func testKeyEnvironmentReplacesConfiguredEnvironments() async throws {
        let transport = StubTransport(json: scopedFlags)
        transport.responseHeaders = ["X-Flagpole-Environment": "sit1"]
        let client = makeClient(transport: transport) { config in
            config.environments = ["production"]
        }
        try await client.start()

        XCTAssertEqual(client.environments, ["sit1"])
        XCTAssertTrue(client.isEnabled("sit-only"))
        XCTAssertFalse(client.isEnabled("prod-only"))
    }

    func testLegacyKeyKeepsConfiguredEnvironments() async throws {
        let transport = StubTransport(json: scopedFlags)
        transport.responseHeaders = ["X-Flagpole-Environment": "*"]
        let client = makeClient(transport: transport) { config in
            config.environments = ["production"]
        }
        try await client.start()

        XCTAssertEqual(client.environments, ["production"])
        XCTAssertFalse(client.isEnabled("sit-only"))
        XCTAssertTrue(client.isEnabled("prod-only"))
    }
}
