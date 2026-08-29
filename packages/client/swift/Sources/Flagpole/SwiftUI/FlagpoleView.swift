#if canImport(SwiftUI)
import SwiftUI

extension View {
    /// Injects `client` into the environment for ``FeatureGate`` and
    /// `@EnvironmentObject`, and (by default) calls ``FlagpoleClient/start()``
    /// while this view is on screen.
    ///
    /// ```swift
    /// @main
    /// struct MyApp: App {
    ///     @StateObject private var flagpole = FlagpoleClient(
    ///         apiKey: "fp_live_…",
    ///         configuration: {
    ///             var c = FlagpoleConfiguration()
    ///             c.environments = ["production"]
    ///             return c
    ///         }()
    ///     )
    ///
    ///     var body: some Scene {
    ///         WindowGroup {
    ///             ContentView().flagpole(flagpole)
    ///         }
    ///     }
    /// }
    /// ```
    public func flagpole(_ client: FlagpoleClient, autoStart: Bool = true) -> some View {
        environmentObject(client)
            .task(id: ObjectIdentifier(client)) {
                guard autoStart else { return }
                try? await client.start()
            }
    }
}
#endif
