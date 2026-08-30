#if canImport(SwiftUI)
import SwiftUI

/// Shows `content` when a flag is on and `fallback` when it is off, reading the
/// ``FlagpoleClient`` from the SwiftUI environment.
///
/// ```swift
/// FeatureGate("new-checkout") {
///     NewCheckoutView()
/// } fallback: {
///     LegacyCheckoutView()
/// }
/// ```
///
/// Put a client in the environment with `.flagpole(client)` or
/// `.environmentObject(client)`.
public struct FeatureGate<Content: View, Fallback: View>: View {
    @EnvironmentObject private var client: FlagpoleClient

    private let name: String
    private let content: () -> Content
    private let fallback: () -> Fallback

    public init(
        _ name: String,
        @ViewBuilder content: @escaping () -> Content,
        @ViewBuilder fallback: @escaping () -> Fallback
    ) {
        self.name = name
        self.content = content
        self.fallback = fallback
    }

    public var body: some View {
        if client.isEnabled(name) {
            content()
        } else {
            fallback()
        }
    }
}

extension FeatureGate where Fallback == EmptyView {
    /// A gate with no fallback — renders nothing when the flag is off.
    public init(_ name: String, @ViewBuilder content: @escaping () -> Content) {
        self.init(name, content: content, fallback: { EmptyView() })
    }
}
#endif
