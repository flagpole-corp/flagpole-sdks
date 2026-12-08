import Foundation

#if canImport(FoundationNetworking)
import FoundationNetworking
#endif

/// The transport ``APIClient`` uses to make requests. Injectable for tests.
protocol FlagTransport: Sendable {
    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse)
}

struct URLSessionTransport: FlagTransport, @unchecked Sendable {
    let session: URLSession

    init(timeout: TimeInterval) {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = timeout
        configuration.waitsForConnectivity = false
        self.session = URLSession(configuration: configuration)
    }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw FlagpoleError.invalidResponse
        }
        return (data, http)
    }
}

/// The flags of one fetch, plus the API key's environment when the key is scoped to one
/// (`nil` for a legacy project-wide key or an API without the header).
struct FlagSet: Sendable {
    let flags: [FeatureFlag]
    let environment: String?
}

/// Minimal REST client for the Flagpole SDK endpoint.
struct APIClient: Sendable {
    /// Response header naming the API key's environment (spec/evaluation.md).
    static let environmentHeader = "X-Flagpole-Environment"

    let apiKey: String
    let baseURL: URL
    let transport: any FlagTransport

    /// `GET /api/feature-flags/sdk` — the full flag set for this API key,
    /// optionally filtered server-side by `environments`.
    func fetchFlags(environments: [String]?) async throws -> FlagSet {
        let endpoint = baseURL.appendingPathComponent("api/feature-flags/sdk")
        guard var components = URLComponents(url: endpoint, resolvingAgainstBaseURL: false) else {
            throw FlagpoleError.invalidResponse
        }
        if let environments, !environments.isEmpty {
            components.queryItems = [
                URLQueryItem(name: "environments", value: environments.joined(separator: ","))
            ]
        }
        guard let url = components.url else {
            throw FlagpoleError.invalidResponse
        }

        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        request.setValue(apiKey, forHTTPHeaderField: "x-api-key")
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        let data: Data
        let response: HTTPURLResponse
        do {
            (data, response) = try await transport.send(request)
        } catch let error as FlagpoleError {
            throw error
        } catch {
            let message = (error as? URLError)?.localizedDescription ?? error.localizedDescription
            throw FlagpoleError.transport(message)
        }

        guard (200..<300).contains(response.statusCode) else {
            throw FlagpoleError.api(
                statusCode: response.statusCode,
                body: String(decoding: data, as: UTF8.self)
            )
        }

        let flags: [FeatureFlag]
        do {
            flags = try JSONDecoder().decode([FeatureFlag].self, from: data)
        } catch {
            throw FlagpoleError.invalidResponse
        }
        let header = response.value(forHTTPHeaderField: Self.environmentHeader)
        return FlagSet(flags: flags, environment: Self.scopedEnvironment(header))
    }

    /// An environment key, or `nil` for `*`, blank or a missing header.
    static func scopedEnvironment(_ header: String?) -> String? {
        guard let value = header?.trimmingCharacters(in: .whitespaces),
            !value.isEmpty, value != "*"
        else { return nil }
        return value
    }
}
