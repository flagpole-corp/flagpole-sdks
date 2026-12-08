import Foundation

@testable import Flagpole

#if canImport(FoundationNetworking)
import FoundationNetworking
#endif

/// A ``FlagTransport`` backed by a caller-supplied handler. Records every request.
///
/// Tests drive it from a single (main) actor, so the unchecked `Sendable`
/// conformance is safe here.
final class StubTransport: FlagTransport, @unchecked Sendable {
    typealias Handler = (URLRequest) throws -> (Int, Data)

    var handler: Handler
    /// Extra response headers, e.g. `X-Flagpole-Environment`.
    var responseHeaders: [String: String] = [:]
    private(set) var requests: [URLRequest] = []

    init(handler: @escaping Handler) {
        self.handler = handler
    }

    /// Convenience: always return `statusCode` with `json` as the body.
    convenience init(status statusCode: Int = 200, json: String) {
        self.init { _ in (statusCode, Data(json.utf8)) }
    }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        requests.append(request)
        let (status, data) = try handler(request)
        let headers = responseHeaders.merging(["Content-Type": "application/json"]) { a, _ in a }
        let response = HTTPURLResponse(
            url: request.url!,
            statusCode: status,
            httpVersion: "HTTP/1.1",
            headerFields: headers
        )!
        return (data, response)
    }
}
