// swift-tools-version:5.9
// Root manifest so Swift Package Manager can install Flagpole from this repository:
//   .package(url: "https://github.com/flagpole-corp/flagpole-sdks.git", from: "0.1.0")
// The SDK lives in packages/client/swift, which keeps its own Package.swift for
// development. Keep the two in sync (CI builds both).
import PackageDescription

let package = Package(
    name: "Flagpole",
    platforms: [
        .iOS(.v15),
        .macOS(.v12),
        .tvOS(.v15),
        .watchOS(.v8),
        .visionOS(.v1),
    ],
    products: [
        .library(name: "Flagpole", targets: ["Flagpole"])
    ],
    targets: [
        .target(
            name: "Flagpole",
            path: "packages/client/swift/Sources/Flagpole"
        ),
        .testTarget(
            name: "FlagpoleTests",
            dependencies: ["Flagpole"],
            path: "packages/client/swift/Tests/FlagpoleTests"
        ),
    ]
)
