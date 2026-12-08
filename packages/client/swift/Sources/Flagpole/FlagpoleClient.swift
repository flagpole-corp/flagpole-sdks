import Combine
import Foundation

#if os(iOS) || os(tvOS) || os(visionOS)
import UIKit
#endif

/// Loads feature flags from Flagpole, keeps them fresh by polling, and evaluates
/// them with environment targeting.
///
/// `FlagpoleClient` is an `ObservableObject`, so SwiftUI views that hold it as a
/// `@StateObject` / `@EnvironmentObject` re-render when the flag set changes.
/// UIKit code can read it directly on the main actor or observe
/// ``FlagpoleClient/objectWillChange``.
///
/// ```swift
/// let client = FlagpoleClient(apiKey: "fp_live_…")
/// try await client.start()
/// if client.isEnabled("new-checkout") { … }
/// ```
///
/// ## Updates are by polling, not streaming
///
/// Unlike the React / React Native / Flutter SDKs, this client does **not** hold
/// a WebSocket. ``start()`` fetches once and then re-fetches every
/// ``FlagpoleConfiguration/pollInterval`` seconds (default 30). On iOS it also
/// refreshes when the app returns to the foreground. A flag change therefore
/// takes up to one poll interval to reach the app; lower the interval or call
/// ``refresh()`` after a known change.
@MainActor
public final class FlagpoleClient: ObservableObject {
    /// Every loaded flag, keyed by ``FeatureFlag/name``.
    @Published public private(set) var flags: [String: FeatureFlag] = [:]

    /// `true` while a fetch is in flight.
    @Published public private(set) var isLoading = false

    /// The error from the most recent fetch, or `nil` if it succeeded.
    @Published public private(set) var lastError: FlagpoleError?

    /// Whether ``start()`` has completed at least once.
    @Published public private(set) var isStarted = false

    /// The configuration this client was created with.
    public let configuration: FlagpoleConfiguration

    private let api: APIClient
    private let environmentFilter: [String]?
    /// From `X-Flagpole-Environment`: replaces the configured environments when set.
    private var serverEnvironment: String?
    private var pollTask: Task<Void, Never>?
    private var foregroundObserver: (any NSObjectProtocol)?

    /// Creates a client. Performs no I/O until ``start()``.
    public convenience init(
        apiKey: String,
        configuration: FlagpoleConfiguration = FlagpoleConfiguration()
    ) {
        self.init(
            apiKey: apiKey,
            configuration: configuration,
            transport: URLSessionTransport(timeout: configuration.requestTimeout)
        )
    }

    init(apiKey: String, configuration: FlagpoleConfiguration, transport: any FlagTransport) {
        self.configuration = configuration
        self.environmentFilter = configuration.environments
        self.api = APIClient(
            apiKey: apiKey,
            baseURL: configuration.resolvedBaseURL,
            transport: transport
        )
    }

    deinit {
        pollTask?.cancel()
        if let foregroundObserver {
            NotificationCenter.default.removeObserver(foregroundObserver)
        }
    }

    // MARK: - Lifecycle

    /// Fetches the initial flag set, then starts polling.
    ///
    /// Throws if the first fetch fails — the client is still usable and keeps
    /// polling, and ``isEnabled(_:)`` returns fallbacks until a later fetch
    /// succeeds. Calling `start()` again just triggers a ``refresh()``.
    public func start() async throws {
        guard pollTask == nil else {
            try await refresh()
            return
        }

        defer { finishStarting() }
        try await refresh()
    }

    /// Re-fetches every flag now. Records ``lastError`` and rethrows on failure.
    public func refresh() async throws {
        isLoading = true
        defer { isLoading = false }

        do {
            let loaded = try await api.fetchFlags(environments: environmentFilter)
            serverEnvironment = loaded.environment
            var next: [String: FeatureFlag] = [:]
            for flag in loaded.flags where matchesEnvironment(flag) {
                next[flag.name] = flag
            }
            flags = next
            lastError = nil
        } catch let error as FlagpoleError {
            lastError = error
            throw error
        } catch {
            let wrapped = FlagpoleError.transport(error.localizedDescription)
            lastError = wrapped
            throw wrapped
        }
    }

    /// Stops polling and removes the foreground observer. Loaded flags stay
    /// readable. Safe to call more than once.
    public func stop() {
        pollTask?.cancel()
        pollTask = nil
        if let foregroundObserver {
            NotificationCenter.default.removeObserver(foregroundObserver)
            self.foregroundObserver = nil
        }
        isStarted = false
    }

    // MARK: - Reads

    /// Whether `name` is on for this client's environments.
    ///
    /// Returns the configured fallback (default `false`) for an unknown flag, a
    /// disabled flag, or a flag whose environments do not intersect
    /// ``FlagpoleConfiguration/environments``. Never throws.
    public func isEnabled(_ name: String) -> Bool {
        guard let flag = flags[name] else {
            return configuration.fallbacks[name] ?? false
        }
        return flag.isEnabled && matchesEnvironment(flag)
    }

    /// The full ``FeatureFlag`` for `name`, or `nil` if it is not loaded.
    public func flag(_ name: String) -> FeatureFlag? {
        flags[name]
    }

    /// A snapshot of every loaded flag.
    public var allFlags: [String: FeatureFlag] {
        flags
    }

    // MARK: - Internals

    private func finishStarting() {
        isStarted = true
        startForegroundObserverIfNeeded()

        let interval = configuration.pollInterval
        guard interval > 0, pollTask == nil else { return }
        let nanoseconds = UInt64((interval * 1_000_000_000).rounded())

        pollTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: nanoseconds)
                guard !Task.isCancelled, let self else { return }
                try? await self.refresh()
            }
        }
    }

    /// The environments this client evaluates for: the API key's environment when the server
    /// reports one (`X-Flagpole-Environment`), otherwise the configured list (`nil` means all).
    public var environments: [String]? {
        if let serverEnvironment { return [serverEnvironment] }
        return environmentFilter
    }

    private func matchesEnvironment(_ flag: FeatureFlag) -> Bool {
        guard !flag.environments.isEmpty else { return true }
        guard let filter = environments, !filter.isEmpty else { return true }
        return flag.environments.contains { filter.contains($0) }
    }

    private func startForegroundObserverIfNeeded() {
        #if os(iOS) || os(tvOS) || os(visionOS)
        guard configuration.refreshOnForeground, foregroundObserver == nil else { return }
        foregroundObserver = NotificationCenter.default.addObserver(
            forName: UIApplication.willEnterForegroundNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor in
                _ = try? await self?.refresh()
            }
        }
        #endif
    }
}
