import Foundation

/// Errors thrown by ``FlagpoleClient/start()`` and ``FlagpoleClient/refresh()``.
///
/// Reads (``FlagpoleClient/isEnabled(_:)``) never throw — they fall back instead.
public enum FlagpoleError: Error, Sendable, Equatable {
    /// The API responded with a non-2xx status.
    case api(statusCode: Int, body: String)

    /// The response was not valid JSON in the expected shape.
    case invalidResponse

    /// A transport-level failure (no connection, timeout, TLS, …). The string is
    /// a human-readable description of the underlying error.
    case transport(String)
}

extension FlagpoleError: LocalizedError {
    public var errorDescription: String? {
        switch self {
        case .api(let statusCode, let body):
            let suffix = body.isEmpty ? "" : ": \(body)"
            return "Flagpole API returned \(statusCode)\(suffix)"
        case .invalidResponse:
            return "Flagpole returned a response that could not be decoded"
        case .transport(let message):
            return "Could not reach Flagpole: \(message)"
        }
    }
}
