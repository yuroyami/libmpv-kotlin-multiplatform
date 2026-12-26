#!/usr/bin/env bash
# Downloads the native library zips of a libmpv-kotlin-multiplatform GitHub release into libmpv-kmp-native/native-libs/,
# verifying each against its .sha256. Default: all four ABIs. The word trees fetches the nine static mpv trees
# instead, into buildscripts/prefix/<platform>/; `./kotlin do checkTrees` then checks them. The word gpl, before any ABI,
# fetches the GPL variant into libmpv-kmp-native/native-libs-gpl/.
#
#   .github/scripts/fetch-natives.sh v0.1.0
#   .github/scripts/fetch-natives.sh v0.1.0 x86_64
#   .github/scripts/fetch-natives.sh v0.1.0 trees
#   .github/scripts/fetch-natives.sh v0.4.0 gpl
#
# LIBMPV_KMP_NATIVES_BASE overrides where the files come from; a file:// URL works, which is how
# CI feeds its own artifacts through the same path as a release.
# Each ABI's archive must hold libmpv.so and libmpv_kmp_render.so. LIBMPV_KMP_CORE_ONLY=1 accepts an archive
# without the canvas library, and then removes the one already installed for that ABI.
set -euo pipefail

tag="${1:?release tag, e.g. v0.1.0}"
shift
variant=""
if [ "${1:-}" = gpl ]; then variant="-gpl"; shift; fi
abis=("$@")
[ ${#abis[@]} -eq 0 ] && abis=(arm64-v8a armeabi-v7a x86 x86_64)

cd "$(dirname "$0")/../.."
base="${LIBMPV_KMP_NATIVES_BASE:-https://github.com/yuroyami/libmpv-kotlin-multiplatform/releases/download/$tag}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

# Downloads <asset> and its .sha256 into $work and checks one against the other.
fetch () {
  curl -fL --retry 3 -o "$work/$1" "$base/$1"
  curl -fL --retry 3 -o "$work/$1.sha256" "$base/$1.sha256"
  ( cd "$work" && shasum -a 256 -c "$1.sha256" )
}

if [ "${abis[*]}" = trees ]; then
  for platform in macos-arm64 ios-arm64 ios-simulator-arm64 ios-simulator-x64 tvos-arm64 tvos-simulator-arm64 linux-x64 linux-arm64 windows-x64; do
    asset="libmpv-kmp-tree-$platform.tar.gz"
    fetch "$asset"
    rm -rf "buildscripts/prefix/$platform"
    mkdir -p buildscripts/prefix
    # tar keeps the usr and local links of the flat layout.
    tar -xzf "$work/$asset" -C buildscripts/prefix
    test -f "buildscripts/prefix/$platform/MANIFEST.txt"
    echo "fetched the $platform tree"
  done
  exit 0
fi

for abi in "${abis[@]}"; do
  asset="libmpv-kmp-natives$variant-$abi.zip"
  fetch "$asset"
  unpacked="$work/$abi.unpacked/$abi"
  mkdir -p "$work/$abi.unpacked"
  unzip -q "$work/$asset" -d "$work/$abi.unpacked"
  # Check the whole archive before anything is replaced, so a bad one leaves the installed libraries alone.
  [ -f "$unpacked/libmpv.so" ] || { echo "$asset has no $abi/libmpv.so" >&2; exit 1; }
  if [ -n "$variant" ]; then
    rm -rf "libmpv-kmp-native/native-libs$variant/$abi"
    mkdir -p "libmpv-kmp-native/native-libs$variant"
    mv "$unpacked" "libmpv-kmp-native/native-libs$variant/$abi"
    echo "fetched the GPL variant for $abi"
    continue
  fi
  if [ ! -f "$unpacked/libmpv_kmp_render.so" ] && [ "${LIBMPV_KMP_CORE_ONLY:-}" != 1 ]; then
    echo "$asset has no $abi/libmpv_kmp_render.so. Set LIBMPV_KMP_CORE_ONLY=1 to install the core alone and remove the canvas library." >&2
    exit 1
  fi
  rm -rf "libmpv-kmp-native/native-libs/$abi"
  mkdir -p libmpv-kmp-native/native-libs "libmpv-kmp-canvas/native-libs/$abi"
  # The render library publishes from libmpv-kmp-canvas, not from the core module. It always comes from the same
  # archive as the core: one from an older fetch would not match the libmpv.so it links.
  rm -f "libmpv-kmp-canvas/native-libs/$abi/libmpv_kmp_render.so"
  if [ -f "$unpacked/libmpv_kmp_render.so" ]; then
    mv "$unpacked/libmpv_kmp_render.so" "libmpv-kmp-canvas/native-libs/$abi/"
  fi
  mv "$unpacked" "libmpv-kmp-native/native-libs/$abi"
  echo "fetched $abi: $(ls "libmpv-kmp-native/native-libs/$abi" | wc -l | tr -d ' ') files"
done
