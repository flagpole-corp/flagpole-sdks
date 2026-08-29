import Foundation

/// Options for a ``FlagpoleClient``.
///
/// ```swift
/// var config = FlagpoleConfiguration()
/// config.environment = .production
/// config.environments = ["production"]
/// config.pollInterval = 15
/// config.fallbacks = ["new-checkout": false]
/// ```
public struct FlagpoleConfiguration: Sendable {
    /// Which Flagpole backend to talk to. Default: ``FlagpoleEnvironment/production``.
    public var environment: FlagpoleEnvironment

    /// Flag environments to load and evaluate against. `nil` loads every
    /// environment. A flag with an empty `environments` list always applies.
    public var environments: [String]?

    /// How often to re-fetch the flag set, in seconds. Default: 30.
    ///
    /// The Swift SDK **polls** — it does not hold a WebSocket (see the type-level
    /// docs on ``FlagpoleClient``). Set this to `0` to disable polling entirely;
    /// the flag set is then whatever ``FlagpoleClient/start()`` loaded plus any
    /// manual ``FlagpoleClient/refresh()``.
    public var pollInterval: TimeInterval

    /// Per-request timeout, in seconds. Default: 10.
    public var requestTimeout: TimeInterval

    /// Value returned by ``FlagpoleClient/isEnabled(_:)`` for a flag that is not
    /// loaded. Missing keys fall back to `false`.
    public var fallbacks: [String: Bool]

    /// On iOS / tvOS / visionOS, refresh the flag set when the app returns to the
    /// foreground. Default: `true`. No effect on macOS / watchOS.
    public var refreshOnForeground: Bool

    /// Overrides the REST base URL derived from ``environment``. For tests and
    /// self-hosted backends.
    public var baseURLOverride: URL?

    public init(
        environment: FlagpoleEnvironment = .production,
        environments: [String]? = nil,
        pollInterval: TimeInterval = 30,
        requestTimeout: TimeInterval = 10,
        fallbacks: [String: Bool] = [:],
        refreshOnForeground: Bool = true,
        baseURLOverride: URL? = nil
    ) {
        self.environment = environment
        self.environments = environments
        self.pollInterval = pollInterval
        self.requestTimeout = requestTimeout
        self.fallbacks = fallbacks
        self.refreshOnForeground = refreshOnForeground
        self.baseURLOverride = baseURLOverride
    }

    var resolvedBaseURL: URL {
        baseURLOverride ?? environment.apiBaseURL
    }
}
