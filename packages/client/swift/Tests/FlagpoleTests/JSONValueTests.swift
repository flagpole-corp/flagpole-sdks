import XCTest

@testable import Flagpole

final class JSONValueTests: XCTestCase {
    private func decode(_ json: String) throws -> JSONValue {
        try JSONDecoder().decode(JSONValue.self, from: Data(json.utf8))
    }

    func testDecodesScalars() throws {
        XCTAssertEqual(try decode(#""hi""#).stringValue, "hi")
        XCTAssertEqual(try decode("42").intValue, 42)
        XCTAssertEqual(try decode("3.5").doubleValue, 3.5)
        XCTAssertEqual(try decode("true").boolValue, true)
        XCTAssertTrue(try decode("null").isNull)
    }

    func testNestedAccess() throws {
        let value = try decode(#"{ "a": { "b": [10, 20, 30] } }"#)
        XCTAssertEqual(value["a"]?["b"]?[1]?.intValue, 20)
        XCTAssertNil(value["a"]?["missing"])
        XCTAssertNil(value["a"]?["b"]?[9])
    }

    func testRoundTripsThroughEncoding() throws {
        let original = try decode(#"{ "n": 1, "s": "x", "arr": [true, null] }"#)
        let data = try JSONEncoder().encode(original)
        let again = try JSONDecoder().decode(JSONValue.self, from: data)
        XCTAssertEqual(original, again)
    }
}
