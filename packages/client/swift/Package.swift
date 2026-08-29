// swift-tools-version:5.9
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
        .library(name: "Flagpole", targets: ["Flagpole"]),
    ],
    targets: [
        .target(name: "Flagpole"),
        .testTarget(
            name: "FlagpoleTests",
            dependencies: ["Flagpole"]
        ),
    ]
)
