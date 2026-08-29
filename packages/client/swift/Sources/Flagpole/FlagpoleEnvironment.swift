import Foundation

/// The Flagpole backend a client talks to.
///
/// This selects the REST host. It is distinct from the *flag* environments
/// passed to ``FlagpoleConfiguration/environments``, which filter which flags
/// are loaded and evaluated.
public enum FlagpoleEnvironment: String, Sendable, CaseIterable {
    case development
    case staging
    case production

    /// REST base URL for this environment.
    public var apiBaseURL: URL {
        switch self {
        case .development:
            return URL(string: "http://localhost:5000")!
        case .staging:
            return URL(string: "https://api.staging.useflagpole.dev")!
        case .production:
            return URL(string: "https://useflagpole-api.onrender.com")!
        }
    }
}

/// The recognised flag environment names. Passing a flag environment that is not
/// in this list simply never matches.
public let flagpoleEnvironments: [String] = FlagpoleEnvironment.allCases.map(\.rawValue)
