#!/usr/bin/env bash
# Packs the frameworks that package-shared.sh wrote into dist/Libmpv.xcframework.zip: macOS, and
# iOS and tvOS with their simulators.
# A Swift package can name the zip as a binary target, with the checksum in dist/Libmpv.xcframework.zip.sha256.
set -euo pipefail
cd "$(dirname "$0")/.."

apple="$PWD/build/apple"
for platform in macos-arm64 ios-arm64 ios-simulator-arm64 ios-simulator-x64 tvos-arm64 tvos-simulator-arm64; do
  [ -d "$apple/$platform/Libmpv.framework" ] || { echo "::error::no framework for $platform; run buildscripts/package-shared.sh $platform first" >&2; exit 1; }
done

# An XCFramework holds one framework for the iOS simulator, so that one has both architectures.
rm -rf "$apple/ios-simulator"
mkdir -p "$apple/ios-simulator"
cp -R "$apple/ios-simulator-arm64/Libmpv.framework" "$apple/ios-simulator/"
lipo -create "$apple/ios-simulator-arm64/Libmpv.framework/Libmpv" "$apple/ios-simulator-x64/Libmpv.framework/Libmpv" \
  -output "$apple/ios-simulator/Libmpv.framework/Libmpv"
codesign --force --sign - "$apple/ios-simulator/Libmpv.framework"

arguments=()
for slice in macos-arm64 ios-arm64 ios-simulator tvos-arm64 tvos-simulator-arm64; do
  arguments+=(-framework "$apple/$slice/Libmpv.framework")
done
mkdir -p dist
rm -rf build/apple/Libmpv.xcframework dist/Libmpv.xcframework.zip
xcodebuild -create-xcframework "${arguments[@]}" -output build/apple/Libmpv.xcframework
find build/apple/Libmpv.xcframework -exec touch -h -t 200001010000 {} +
# zip -y keeps the links of the macOS framework.
( cd build/apple && find Libmpv.xcframework -print | LC_ALL=C sort | zip -q -X -y ../../dist/Libmpv.xcframework.zip -@ )
( cd dist && shasum -a 256 Libmpv.xcframework.zip > Libmpv.xcframework.zip.sha256 )
ls -l dist/Libmpv.xcframework.zip
