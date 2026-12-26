#!/usr/bin/env bash
# Links the static mpv tree of one platform into one shared library, and packs it for apps that are not in Kotlin.
#   buildscripts/package-shared.sh macos-arm64
#
# The library holds FFmpeg and every other dependency, and exports the functions of mpv's four headers only.
# A desktop platform gives dist/libmpv-<platform>.tar.gz: the library, the headers, a pkg-config file, a CMake
# package, the licences and BUILD-INFO.txt. An Apple platform gives build/apple/<platform>/Libmpv.framework, which
# buildscripts/package-xcframework.sh packs. macOS gives both.
set -euo pipefail

platform="${1:?platform, e.g. macos-arm64}"
cd "$(dirname "$0")/.."
root="$PWD"
. buildscripts/include/depinfo.sh
. buildscripts/include/build-info.sh
. buildscripts/include/platforms.sh

tree="$root/buildscripts/prefix/$platform"
[ -f "$tree/lib/pkgconfig/mpv.pc" ] || { echo "::error::$tree has no mpv; run buildscripts/buildall.sh --platform $platform first" >&2; exit 1; }
cd buildscripts
loadplatform "$platform"
cd "$root"

headers="$tree/include/mpv"
# mpv names its library after the version of the client API, as in libmpv.so.2.
api="$(sed -n 's/^#define MPV_CLIENT_API_VERSION MPV_MAKE_VERSION(\([0-9]*\), \([0-9]*\)).*/\1.\2.0/p' "$headers/client.h")"
major="${api%%.*}"
[ -n "$major" ] || { echo "::error::no client API version in $headers/client.h" >&2; exit 1; }

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

# The C API: every function that the headers mark with MPV_EXPORT.
for header in client render render_gl stream_cb; do
  sed -n 's/^MPV_EXPORT .*[ *]\(mpv_[a-z0-9_]*\)(.*/\1/p' "$headers/$header.h"
done | LC_ALL=C sort -u > "$work/api.txt"
grep -qx mpv_create "$work/api.txt" || { echo "::error::no mpv_create in the headers" >&2; exit 1; }

# The link line of the tree, with each -l<name> that the tree holds as the path of its archive.
libs=()
for flag in $(PKG_CONFIG_SYSROOT_DIR="$tree" PKG_CONFIG_LIBDIR="$tree/lib/pkgconfig" pkg-config --static --libs mpv); do
  case "$flag" in
    -L*) ;;
    -l*) if [ -f "$tree/lib/lib${flag#-l}.a" ]; then libs+=("$tree/lib/lib${flag#-l}.a"); else libs+=("$flag"); fi ;;
    *) libs+=("$flag") ;;
  esac
done

# An undefined symbol per function makes the linker take it from libmpv.a.
wanted=()
case "$platform" in
  macos-*|ios-*|tvos-*)
    while read -r f; do wanted+=("-Wl,-u,_$f"); done < "$work/api.txt"
    sed 's/^/_/' "$work/api.txt" > "$work/exports"
    library="libmpv.$major.dylib"
    # shellcheck disable=SC2086
    link () { $CXX $link_flags -dynamiclib "${wanted[@]}" "${libs[@]}" -Wl,-exported_symbols_list,"$work/exports" -Wl,-dead_strip \
      -Wl,-install_name,"$1" -Wl,-compatibility_version,"$major" -Wl,-current_version,"$api" -o "$2"; }
    link "@rpath/$library" "$work/$library"
    "$STRIP" -x "$work/$library"
    ;;
  linux-*)
    while read -r f; do wanted+=("-Wl,-u,$f"); done < "$work/api.txt"
    { echo "{ global:"; sed 's/$/;/' "$work/api.txt"; echo "local: *; };"; } > "$work/exports"
    library="libmpv.so.$major"
    # shellcheck disable=SC2086
    $CXX $link_flags -shared -static-libstdc++ -static-libgcc "${wanted[@]}" "${libs[@]}" -Wl,--version-script="$work/exports" \
      -Wl,--no-undefined -Wl,--gc-sections -Wl,--strip-debug -Wl,-soname,"$library" -o "$work/$library"
    ;;
  windows-*)
    while read -r f; do wanted+=("-Wl,-u,$f"); done < "$work/api.txt"
    library="libmpv-$major.dll"
    { echo "LIBRARY $library"; echo EXPORTS; cat "$work/api.txt"; } > "$work/mpv.def"
    $CXX -shared -static -Wl,-Bstatic "${wanted[@]}" "${libs[@]}" "$work/mpv.def" -Wl,--strip-debug \
      -Wl,--out-implib,"$work/libmpv.dll.a" -o "$work/$library"
    # The mingwX64 library links the DLL, so the tree holds both files. package-tree.sh packs the import library.
    cp "$work/libmpv.dll.a" "$tree/lib/"
    cp "$work/$library" "$tree/bin/"
    ;;
esac

# The library exports the C API and nothing else.
case "$platform" in
  macos-*|ios-*|tvos-*) nm -gU "$work/$library" | awk '{print $NF}' | sed 's/^_//' ;;
  linux-*) "$NM" -D --defined-only "$work/$library" 2>/dev/null | awk '{print $NF}' | sed 's/@.*//' ;;
  windows-*) "$(dirname "$NM")/llvm-readobj" --coff-exports "$work/$library" | sed -n 's/^ *Name: //p' ;;
esac | LC_ALL=C sort -u > "$work/exported.txt"
if ! diff "$work/api.txt" "$work/exported.txt"; then
  echo "::error::$library of $platform does not export exactly the functions of the headers" >&2
  exit 1
fi

# The licence texts, of the sources that download-deps.sh fetched.
licences="$work/licenses"
mkdir -p "$licences"
licence () { [ -f "buildscripts/deps/$1/$2" ] || { echo "::error::no $2 of $1" >&2; exit 1; }; cp "buildscripts/deps/$1/$2" "$licences/$1-$(basename "$2")"; }
licence mpv LICENSE.LGPL
licence mpv Copyright
licence ffmpeg LICENSE.md
licence ffmpeg COPYING.LGPLv2.1
licence ffmpeg COPYING.LGPLv3
# The LGPL 3 adds its terms to the text of the GPL 3.
licence ffmpeg COPYING.GPLv3
licence libass COPYING
licence libplacebo LICENSE
licence dav1d COPYING
licence mbedtls LICENSE
licence harfbuzz COPYING
licence freetype2 docs/FTL.TXT
licence fribidi COPYING
licence unibreak LICENCE
licence libxml2 Copyright
case "$platform" in ios-*|tvos-*) ;; *) sed -n '/^\* Copyright (C)/,$p' buildscripts/deps/lua/src/lua.h > "$licences/lua-LICENSE" ;; esac
case "$platform" in
  linux-*) licence fontconfig COPYING; licence alsa COPYING ;;
  windows-*) licence zlib LICENSE; licence llvm-mingw LICENSE.TXT ;;
esac

if [[ "$platform" != ios-* && "$platform" != tvos-* ]]; then
  name="libmpv-$platform"
  out="$work/$name"
  mkdir -p "$out/include/mpv" "$out/lib/pkgconfig" "$out/lib/cmake/mpv" dist
  cp "$headers"/{client,render,render_gl,stream_cb}.h "$out/include/mpv/"
  cp -R "$licences" "$out/"
  write_build_info "$platform" > "$out/BUILD-INFO.txt"
  case "$platform" in
    macos-*) cp "$work/$library" "$out/lib/"; ln -s "$library" "$out/lib/libmpv.dylib"; location="lib/$library" implib= ;;
    linux-*) cp "$work/$library" "$out/lib/"; ln -s "$library" "$out/lib/libmpv.so"; location="lib/$library" implib= ;;
    windows-*)
      mkdir "$out/bin"; cp "$work/$library" "$out/bin/"; cp "$work/libmpv.dll.a" "$out/lib/"
      # The same import library under the name that MSVC looks for.
      cp "$work/libmpv.dll.a" "$out/lib/mpv.lib"
      location="bin/$library" implib="lib/mpv.lib" ;;
  esac
  cat > "$out/lib/pkgconfig/mpv.pc" <<PC
prefix=\${pcfiledir}/../..
includedir=\${prefix}/include
libdir=\${prefix}/lib

Name: mpv
Description: mpv media player client library
Version: $api
Libs: -L\${libdir} -lmpv
Cflags: -I\${includedir}
PC
  {
    echo 'get_filename_component(_mpv_prefix "${CMAKE_CURRENT_LIST_DIR}/../../.." ABSOLUTE)'
    echo 'if(NOT TARGET mpv::mpv)'
    echo '  add_library(mpv::mpv SHARED IMPORTED)'
    echo '  set_target_properties(mpv::mpv PROPERTIES'
    echo '    INTERFACE_INCLUDE_DIRECTORIES "${_mpv_prefix}/include"'
    [ -z "$implib" ] || echo "    IMPORTED_IMPLIB \"\${_mpv_prefix}/$implib\""
    echo "    IMPORTED_LOCATION \"\${_mpv_prefix}/$location\")"
    echo 'endif()'
  } > "$out/lib/cmake/mpv/mpv-config.cmake"
  cat > "$out/lib/cmake/mpv/mpv-config-version.cmake" <<CMAKE
set(PACKAGE_VERSION "$api")
if(PACKAGE_FIND_VERSION_MAJOR EQUAL $major AND NOT PACKAGE_FIND_VERSION VERSION_GREATER PACKAGE_VERSION)
  set(PACKAGE_VERSION_COMPATIBLE TRUE)
endif()
if(NOT PACKAGE_FIND_VERSION)
  set(PACKAGE_VERSION_COMPATIBLE TRUE)
endif()
CMAKE
  find "$out" -exec touch -h -t 200001010000 {} +
  ( cd "$work" && find "$name" -print | LC_ALL=C sort | tar -cf - --no-recursion --uid 0 --gid 0 -T - | gzip -n ) > "dist/$name.tar.gz"
  ( cd dist && shasum -a 256 "$name.tar.gz" > "$name.tar.gz.sha256" )
  ls -l "dist/$name.tar.gz"
fi

if [[ "$platform" == macos-* || "$platform" == ios-* || "$platform" == tvos-* ]]; then
  framework="build/apple/$platform/Libmpv.framework"
  rm -rf "$framework"
  # A macOS framework keeps its files in a version folder. An iOS or tvOS framework is flat.
  if [[ "$platform" == macos-* ]]; then
    base="$framework/Versions/A" resources="$framework/Versions/A/Resources" plist="$framework/Versions/A/Resources/Info.plist"
    install_name="@rpath/Libmpv.framework/Versions/A/Libmpv" minimum="LSMinimumSystemVersion" sdk=MacOSX version=$MACOSX_DEPLOYMENT_TARGET
  else
    base="$framework" resources="$framework" plist="$framework/Info.plist"
    install_name="@rpath/Libmpv.framework/Libmpv" minimum="MinimumOSVersion" version=15.0
    case "$platform" in
      ios-arm64) sdk=iPhoneOS ;;
      ios-simulator-*) sdk=iPhoneSimulator ;;
      tvos-arm64) sdk=AppleTVOS ;;
      tvos-simulator-*) sdk=AppleTVSimulator ;;
    esac
  fi
  mkdir -p "$base/Headers" "$base/Modules" "$resources"
  cp "$headers"/{client,render,render_gl,stream_cb}.h "$base/Headers/"
  cp -R "$licences" "$resources/"
  write_build_info "$platform" > "$resources/BUILD-INFO.txt"
  printf 'framework module Libmpv {\n  header "client.h"\n  header "render.h"\n  header "render_gl.h"\n  header "stream_cb.h"\n  export *\n}\n' > "$base/Modules/module.modulemap"
  link "$install_name" "$base/Libmpv"
  "$STRIP" -x "$base/Libmpv"
  cat > "$plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>CFBundleDevelopmentRegion</key><string>en</string>
	<key>CFBundleExecutable</key><string>Libmpv</string>
	<key>CFBundleIdentifier</key><string>io.github.yuroyami.libmpv.Libmpv</string>
	<key>CFBundleInfoDictionaryVersion</key><string>6.0</string>
	<key>CFBundleName</key><string>Libmpv</string>
	<key>CFBundlePackageType</key><string>FMWK</string>
	<key>CFBundleShortVersionString</key><string>$v_mpv</string>
	<key>CFBundleVersion</key><string>$v_mpv</string>
	<key>CFBundleSupportedPlatforms</key><array><string>$sdk</string></array>
	<key>$minimum</key><string>$version</string>
</dict>
</plist>
PLIST
  if [[ "$platform" == macos-* ]]; then
    ln -s A "$framework/Versions/Current"
    for entry in Libmpv Headers Modules Resources; do ln -s "Versions/Current/$entry" "$framework/$entry"; done
  fi
  codesign --force --sign - "$framework"
  echo "$framework"
fi
