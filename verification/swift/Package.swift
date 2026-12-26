// swift-tools-version: 5.9
// A project in Swift alone that uses the XCFramework of mpv. scripts/check-xcframework.sh builds and runs it.
import PackageDescription

let package = Package(
    name: "LibmpvCheck",
    platforms: [.macOS(.v12), .iOS(.v15), .tvOS(.v15)],
    products: [.library(name: "Player", targets: ["Player"])],
    targets: [
        .binaryTarget(name: "Libmpv", path: "Libmpv.xcframework"),
        .target(name: "Player", dependencies: ["Libmpv"]),
        .executableTarget(name: "play", dependencies: ["Player"]),
    ]
)
