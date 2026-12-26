#!/usr/bin/env bash
# Builds verification/swift, a project in Swift alone, against dist/Libmpv.xcframework.zip. It plays a clip on macOS and
# compiles for iOS, tvOS and their simulators. No simulator starts.
set -euo pipefail
cd "$(dirname "$0")/.."

zip="$PWD/dist/Libmpv.xcframework.zip"
[ -f "$zip" ] || { echo "no $zip; run buildscripts/package-xcframework.sh first" >&2; exit 1; }
cd verification/swift
rm -rf Libmpv.xcframework .build
unzip -q "$zip"
swift run play
for destination in 'iOS' 'iOS Simulator' 'tvOS' 'tvOS Simulator'; do
  # Only the iOS simulator has an Intel build.
  archs=arm64
  if [ "$destination" = 'iOS Simulator' ]; then archs='arm64 x86_64'; fi
  xcodebuild build -quiet -scheme Player -destination "generic/platform=$destination" -derivedDataPath .build/xcode ARCHS="$archs" ONLY_ACTIVE_ARCH=NO CODE_SIGNING_ALLOWED=NO
  echo "built for $destination"
done
