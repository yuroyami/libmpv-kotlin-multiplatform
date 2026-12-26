#!/usr/bin/env bash
# Builds verification/c against the unpacked dist/libmpv-<platform>.tar.gz and plays a clip, once through CMake and,
# where pkg-config exists, once through pkg-config.
#   scripts/check-shared-library.sh linux-x64
set -euo pipefail
cd "$(dirname "$0")/.."

platform="${1:?platform, e.g. linux-x64}"
work="build/shared-library-check"
rm -rf "$work"
mkdir -p "$work"
tar -xzf "dist/libmpv-$platform.tar.gz" -C "$work"
# Git Bash on Windows answers a Windows path for pwd -W, which CMake needs.
package="$(pwd -W 2>/dev/null || pwd)/$work/libmpv-$platform"

cmake -S verification/c -B "$work/cmake" -DCMAKE_PREFIX_PATH="$package"
cmake --build "$work/cmake" --config Release
ctest --test-dir "$work/cmake" -C Release --output-on-failure

if [[ "$platform" != windows-* ]] && command -v pkg-config > /dev/null; then
  export PKG_CONFIG_PATH="$package/lib/pkgconfig"
  # shellcheck disable=SC2046
  cc verification/c/main.c $(pkg-config --cflags --libs mpv) -Wl,-rpath,"$package/lib" -o "$work/play"
  "$work/play"
fi
