#!/bin/bash -e
# Compiles libmpv_kmp_jni.so and copies every prebuilt library, plus the NDK's libc++_shared.so,
# into libmpv-kmp-native/native-libs/<abi>/, or native-libs-gpl/<abi>/ with --gpl, for the one architecture buildall.sh was given.
set -eo pipefail

DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
BUILD="$DIR/.."

. "$BUILD"/include/path.sh
. "$BUILD"/include/depinfo.sh

# buildall.sh --arch <arch> sets prefix_dir; the Android ABI follows from it.
# The GPL variant goes into folders of its own.
variant=
[ "${licence:-lgpl}" == "gpl" ] && variant=-gpl
core_libs="$ROOT/libmpv-kmp-native/native-libs$variant"
render_libs="$ROOT/libmpv-kmp-canvas/native-libs"
objects="$ROOT/build/ndk-obj$variant"
arch="$(basename "${prefix_dir:-}")"
case "${arch%-gpl}" in
	armv7l) abi=armeabi-v7a; export PREFIX32="$prefix_dir" ;;
	arm64) abi=arm64-v8a; export PREFIX64="$prefix_dir" ;;
	x86_64) abi=x86_64; export PREFIX_X64="$prefix_dir" ;;
	x86) abi=x86; export PREFIX_X86="$prefix_dir" ;;
	*) echo >&2 "Error: run this through buildall.sh --arch <arch>, which sets prefix_dir"; exit 255 ;;
esac

if [ "$1" == "clean" ]; then
	rm -rf "$objects" "$ROOT/build/ndk-render-libs" "${core_libs:?}/$abi"
	[ -n "$variant" ] || rm -rf "${render_libs:?}/$abi"
	exit 0
fi
[ "$1" == "build" ] || exit 255

if [ ! -f "$prefix_dir/lib/libmpv.so" ]; then
	echo >&2 "Error: no libmpv.so in $prefix_dir; build mpv for this arch first"
	exit 255
fi

# First run: the core libraries, at the AAR's minSdk (APP_PLATFORM in Application.mk).
ndk-build -C "$ROOT/libmpv-kmp-native/native" \
	NDK_LIBS_OUT="$core_libs" NDK_OUT="$objects/core" \
	-j${cores:-4}

# The NDK's libc++_shared.so carries its full debug info, about 7.5 MB per ABI, and ndk-build keeps
# ours. The symbol tables stay, so a crash still names its functions; the NDK keeps unstripped
# copies with the same build ID for full symbolication.
llvm-strip --strip-debug "$core_libs/$abi/libc++_shared.so"
llvm-strip --strip-debug "$core_libs/$abi/libmpv_kmp_jni.so"

# The render library links libmpv.so alone, by its name, so the one of the LGPL build also runs with the GPL libraries.
[ -n "$variant" ] && exit 0

# Second run: libmpv_kmp_render.so, at API 26, the canvas module's minSdk. It gets its own output
# directory, because ndk-build empties every ABI directory of NDK_LIBS_OUT it installs into.
render_out="$ROOT/build/ndk-render-libs"
rm -rf "$render_out"
ndk-build -C "$ROOT/libmpv-kmp-native/native" LIBMPV_KMP_RENDER=1 APP_PLATFORM=android-26 \
	NDK_LIBS_OUT="$render_out" NDK_OUT="$objects/render" \
	-j${cores:-4}

# libmpv_kmp_render.so belongs to libmpv-kmp-canvas, which publishes it. Leaving it beside the core
# libraries puts the same file in two AARs, and AGP refuses to merge them.
mkdir -p "$render_libs/$abi"
cp "$render_out/$abi/libmpv_kmp_render.so" "$render_libs/$abi/"

llvm-strip --strip-debug "$render_libs/$abi/libmpv_kmp_render.so"
