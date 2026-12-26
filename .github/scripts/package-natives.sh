#!/usr/bin/env bash
# Packages one ABI's native libraries into dist/libmpv-kmp-natives-<abi>.zip plus a .sha256, with a
# BUILD-INFO.txt naming every pinned version and commit. The same input gives the same bytes:
# fixed timestamps, sorted entries, no date inside.
#
# It also packages dist/libmpv-kmp-symbols-<abi>.zip: the unstripped copies of the same libraries,
# for a crash reporter or ndk-stack. Each one must carry the build id of its packaged copy.
#
# COMPONENTS.txt in the first zip lists the parts of FFmpeg and mpv that the build turned on.
# With --gpl it packages the GPL variant, as libmpv-kmp-natives-gpl-<abi>.zip and libmpv-kmp-symbols-gpl-<abi>.zip.
# That variant has no libmpv_kmp_render.so, because the one of the LGPL build fits it.
#
#   .github/scripts/package-natives.sh arm64-v8a
#   .github/scripts/package-natives.sh --gpl arm64-v8a
set -euo pipefail

variant=""
licence="LGPL-3.0-or-later"
if [ "${1:-}" = --gpl ]; then variant="-gpl"; licence="GPL-3.0-or-later"; shift; fi

abi="${1:?abi, e.g. arm64-v8a}"
cd "$(dirname "$0")/../.."
. buildscripts/include/depinfo.sh

src="libmpv-kmp-native/native-libs$variant/$abi"
# The canvas module's own library travels in the same zip, under the same ABI directory.
render="libmpv-kmp-canvas/native-libs/$abi"
[ -d "$src" ] || { echo "::error::$src does not exist; run buildscripts/buildall.sh first" >&2; exit 1; }
[ -n "$variant" ] || [ -f "$render/libmpv_kmp_render.so" ] || { echo "::error::$render/libmpv_kmp_render.so is missing" >&2; exit 1; }
for lib in libavcodec libavfilter libavformat libavutil libswresample libswscale libmpv libmpv_kmp_jni libc++_shared; do
  [ -f "$src/$lib.so" ] || { echo "::error::$src/$lib.so is missing" >&2; exit 1; }
done

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/$abi" dist
cp "$src"/*.so "$work/$abi/"
[ -n "$variant" ] || cp "$render"/libmpv_kmp_render.so "$work/$abi/"

# settings.publishing.version, as buildscripts/package-tree.sh reads it for the trees.
version="$(sed -n 's/^    version:[[:space:]]*//p' library.module-template.yaml | tr -d '[:space:]')"
[ -n "$version" ] || { echo "::error::no version in library.module-template.yaml" >&2; exit 1; }

{
  echo "libmpv-kmp=$version"
  echo "abi=$abi"
  echo "licence=$licence"
  echo "ndk=$v_ndk"
  echo "api=21"
  for dep in mpv ffmpeg libass libplacebo dav1d mbedtls harfbuzz freetype2 fribidi unibreak lua libxml2 fontconfig; do
    ver_key="v_${dep/freetype2/freetype}"
    commit="$(cat "buildscripts/deps/$dep/.libmpv-kmp-commit" 2>/dev/null || echo unknown)"
    echo "$dep=${!ver_key} $commit"
  done
} > "$work/BUILD-INFO.txt"

# docs/gpl-only-parts.txt comes from this file: scripts/gpl-only-parts.sh.
case "$abi" in
  arm64-v8a) prefix=arm64 suffix=-arm64 ;;
  armeabi-v7a) prefix=armv7l suffix= ;;
  x86_64) prefix=x86_64 suffix=-x64 ;;
  x86) prefix=x86 suffix=-x86 ;;
esac
{
  sed -n 's/^#define CONFIG_\([A-Z0-9_]*\) 1$/ffmpeg \1/p' "buildscripts/prefix/$prefix$variant/share/ffmpeg/config_components.h"
  sed -n 's/^#define HAVE_\([A-Z0-9_]*\) 1$/mpv \1/p' "buildscripts/deps/mpv/_build$suffix$variant/config.h"
} | tr '[:upper:]' '[:lower:]' | LC_ALL=C sort > "$work/COMPONENTS.txt"
grep -q '^ffmpeg ' "$work/COMPONENTS.txt" && grep -q '^mpv ' "$work/COMPONENTS.txt" || { echo "::error::no component list from the prefix of FFmpeg and the build folder of mpv" >&2; exit 1; }

find "$work" -exec touch -t 200001010000 {} +
out="$PWD/dist/libmpv-kmp-natives$variant-$abi.zip"
rm -f "$out"
( cd "$work" && { echo BUILD-INFO.txt; echo COMPONENTS.txt; find "$abi" -type f | sort; } | zip -X -q "$out" -@ )
( cd dist && shasum -a 256 "libmpv-kmp-natives$variant-$abi.zip" > "libmpv-kmp-natives$variant-$abi.zip.sha256" )
ls -l dist/libmpv-kmp-natives$variant-$abi.zip*

# The unstripped copies: ndk-build keeps one of every library it installs, the prebuilt ones too,
# under its object directory, before it strips what goes into native-libs.
objects="build/ndk-obj$variant/core/local/$abi"
render_objects="build/ndk-obj/render/local/$abi"
readelf_bin="$(command -v readelf || command -v llvm-readelf || true)"
[ -n "$readelf_bin" ] || { echo "::error::no readelf to read build ids with" >&2; exit 1; }
build_id() { "$readelf_bin" -n "$1" 2>/dev/null | awk '/Build ID/ { print $3; exit }'; }

symbols="$work/symbols"
mkdir -p "$symbols/$abi"
for packaged in "$work/$abi"/*.so; do
  name="$(basename "$packaged")"
  # The NDK itself keeps the unstripped libc++_shared.so, with the same build id.
  [ "$name" = "libc++_shared.so" ] && continue
  unstripped="$objects/$name"
  [ "$name" = "libmpv_kmp_render.so" ] && unstripped="$render_objects/$name"
  [ -f "$unstripped" ] || { echo "::error::no unstripped $name under $objects" >&2; exit 1; }
  id="$(build_id "$unstripped")"
  [ -n "$id" ] || { echo "::error::$name has no build id, so a crash could not be matched to its symbols" >&2; exit 1; }
  [ "$id" = "$(build_id "$packaged")" ] || { echo "::error::$name: the packaged and the unstripped copy differ in build id" >&2; exit 1; }
  cp "$unstripped" "$symbols/$abi/"
done
cp "$work/BUILD-INFO.txt" "$symbols/"

find "$symbols" -exec touch -t 200001010000 {} +
symbols_out="$PWD/dist/libmpv-kmp-symbols$variant-$abi.zip"
rm -f "$symbols_out"
( cd "$symbols" && { echo BUILD-INFO.txt; find "$abi" -type f | sort; } | zip -X -q "$symbols_out" -@ )
( cd dist && shasum -a 256 "libmpv-kmp-symbols$variant-$abi.zip" > "libmpv-kmp-symbols$variant-$abi.zip.sha256" )
ls -l dist/libmpv-kmp-symbols$variant-$abi.zip*
