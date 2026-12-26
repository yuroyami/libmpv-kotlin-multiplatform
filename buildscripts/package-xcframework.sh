#!/usr/bin/env bash
# Packs the frameworks that package-shared.sh wrote into dist/Libmpv.xcframework.zip: iOS, the iOS simulator and macOS.
# A Swift package can name the zip as a binary target, with the checksum in dist/Libmpv.xcframework.zip.sha256.
set -euo pipefail
cd "$(dirname "$0")/.."

arguments=()
for platform in macos-arm64 ios-arm64 ios-simulator-arm64; do
  framework="$PWD/build/apple/$platform/Libmpv.framework"
  [ -d "$framework" ] || { echo "::error::no $framework; run buildscripts/package-shared.sh $platform first" >&2; exit 1; }
  arguments+=(-framework "$framework")
done
mkdir -p dist
rm -rf build/apple/Libmpv.xcframework dist/Libmpv.xcframework.zip
xcodebuild -create-xcframework "${arguments[@]}" -output build/apple/Libmpv.xcframework
find build/apple/Libmpv.xcframework -exec touch -h -t 200001010000 {} +
# zip -y keeps the links of the macOS framework.
( cd build/apple && find Libmpv.xcframework -print | LC_ALL=C sort | zip -q -X -y ../../dist/Libmpv.xcframework.zip -@ )
( cd dist && shasum -a 256 Libmpv.xcframework.zip > Libmpv.xcframework.zip.sha256 )
ls -l dist/Libmpv.xcframework.zip
