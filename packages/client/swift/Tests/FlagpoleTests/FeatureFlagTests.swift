import XCTest

@testable import Flagpole

final class FeatureFlagTests: XCTestCase {
    func testDecodesFullPayload() throws {
        let json = """
            {
              "_id": "abc123",
              "name": "promo-2026",
              "description": "spring promo",
              "isEnabled": true,
              "project": "web",
              "organization": "acme",
              "environments": ["production", "staging"],
              "conditions": { "rollout": { "percentage": 25 } },
              "createdAt": "2026-03-01T12:00:00Z",
              "updatedAt": "2026-03-02T09:30:00.500Z"
            }
            """
        let flag = try JSONDecoder().decode(FeatureFlag.self, from: Data(json.utf8))

        XCTAssertEqual(flag.id, "abc123")
        XCTAssertEqual(flag.name, "promo-2026")
        XCTAssertEqual(flag.description, "spring promo")
        XCTAssertTrue(flag.isEnabled)
        XCTAssertEqual(flag.environments, ["production", "staging"])
        XCTAssertEqual(flag.conditions["rollout"]?["percentage"]?.intValue, 25)
        XCTAssertNotNil(flag.createdAt)
        XCTAssertNotNil(flag.updatedAt)
    }

    func testToleratesMissingFields() throws {
        let json = #"{ "name": "minimal" }"#
        let flag = try JSONDecoder().decode(FeatureFlag.self, from: Data(json.utf8))

        XCTAssertEqual(flag.name, "minimal")
        XCTAssertEqual(flag.id, "")
        XCTAssertFalse(flag.isEnabled)
        XCTAssertEqual(flag.environments, [])
        XCTAssertTrue(flag.conditions.isEmpty)
        XCTAssertNil(flag.createdAt)
    }

    func testFallsBackToPlainIDKey() throws {
        let json = #"{ "id": "plain", "name": "x", "isEnabled": true }"#
        let flag = try JSONDecoder().decode(FeatureFlag.self, from: Data(json.utf8))
        XCTAssertEqual(flag.id, "plain")
    }

    func testDecodesArray() throws {
        let json = """
            [
              { "_id": "1", "name": "a", "isEnabled": true },
              { "_id": "2", "name": "b", "isEnabled": false }
            ]
            """
        let flags = try JSONDecoder().decode([FeatureFlag].self, from: Data(json.utf8))
        XCTAssertEqual(flags.map(\.name), ["a", "b"])
    }
}
