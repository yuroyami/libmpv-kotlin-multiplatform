#!/usr/bin/env bash
# Builds swift/, the Swift layer, against dist/LibmpvKmp.xcframework.zip, and plays a clip with it on macOS. It also
# compiles the layer and the SwiftUI sample for each other platform that the framework has. No simulator starts.
set -euo pipefail
cd "$(dirname "$0")/.."

zip="$PWD/dist/LibmpvKmp.xcframework.zip"
[ -f "$zip" ] || { echo "no $zip; run scripts/apple_frameworks.py --xcframework first" >&2; exit 1; }
cd swift
rm -rf LibmpvKmp.xcframework .build
unzip -q "$zip"
swift build
swift run check

build () {
  [ -n "$(find LibmpvKmp.xcframework -maxdepth 1 -name "$1")" ] || return 0
  xcodebuild build -quiet -scheme LibmpvSwift-Package -destination "generic/platform=$2" -derivedDataPath .build/xcode ARCHS="$3" ONLY_ACTIVE_ARCH=NO CODE_SIGNING_ALLOWED=NO
  echo "built for $2"
}
build ios-arm64 iOS arm64
build ios-arm64-simulator 'iOS Simulator' arm64
build ios-arm64_x86_64-simulator 'iOS Simulator' 'arm64 x86_64'
build tvos-arm64 tvOS arm64
build tvos-arm64-simulator 'tvOS Simulator' arm64
