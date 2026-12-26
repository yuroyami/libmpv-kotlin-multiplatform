// swift-tools-version: 5.9
// The Swift layer over LibmpvKmp.xcframework. scripts/check-swift-layer.sh puts the framework here, then builds and runs it.
import PackageDescription

let package = Package(
    name: "LibmpvSwift",
    platforms: [.macOS(.v12), .iOS(.v15), .tvOS(.v15)],
    products: [.library(name: "LibmpvSwift", targets: ["LibmpvSwift"])],
    targets: [
        .binaryTarget(name: "LibmpvKmp", path: "LibmpvKmp.xcframework"),
        .target(name: "LibmpvSwift", dependencies: ["LibmpvKmp"]),
        .executableTarget(name: "check", dependencies: ["LibmpvSwift"]),
        .executableTarget(name: "SwiftUISample", dependencies: ["LibmpvSwift"]),
    ]
)
