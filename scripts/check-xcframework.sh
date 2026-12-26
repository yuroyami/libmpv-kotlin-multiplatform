#!/usr/bin/env bash
# Builds verification/swift, a project in Swift alone, against dist/Libmpv.xcframework.zip. It plays a clip on macOS and
# compiles for the iOS simulator and for iOS. No simulator starts.
set -euo pipefail
cd "$(dirname "$0")/.."

zip="$PWD/dist/Libmpv.xcframework.zip"
[ -f "$zip" ] || { echo "no $zip; run buildscripts/package-xcframework.sh first" >&2; exit 1; }
cd verification/swift
rm -rf Libmpv.xcframework .build
unzip -q "$zip"
swift run play
for destination in 'generic/platform=iOS Simulator' 'generic/platform=iOS'; do
  xcodebuild build -quiet -scheme Player -destination "$destination" -derivedDataPath .build/xcode ARCHS=arm64 CODE_SIGNING_ALLOWED=NO
  echo "built for $destination"
done
