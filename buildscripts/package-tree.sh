#!/usr/bin/env bash
# Packages the static mpv tree of one platform into dist/libmpv-kmp-tree-<platform>.tar.gz plus a .sha256.
# The tarball holds include/, lib/ (archives and pkgconfig/), BUILD-INFO.txt and MANIFEST.txt, the list of
# every file under lib/. The build files of the tree (toolchain.env, crossfile.txt) stay out: they hold
# paths of the machine that built it.
#
#   buildscripts/package-tree.sh macos-arm64
set -euo pipefail

platform="${1:?platform, e.g. macos-arm64}"
cd "$(dirname "$0")/.."
. buildscripts/include/depinfo.sh
. buildscripts/include/build-info.sh

tree="buildscripts/prefix/$platform"
[ -f "$tree/lib/pkgconfig/mpv.pc" ] || { echo "::error::$tree has no mpv; run buildscripts/buildall.sh --platform $platform first" >&2; exit 1; }

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
out="$work/$platform"
mkdir -p "$out/lib/pkgconfig" dist
cp -R "$tree/include" "$out/"
cp "$tree"/lib/*.a "$out/lib/"
cp "$tree"/lib/pkgconfig/*.pc "$out/lib/pkgconfig/"
# The same flat layout as buildall.sh makes, so the prefix /usr/local in the .pc files resolves.
ln -s . "$out/usr"
ln -s . "$out/local"
# FFmpeg writes the absolute library folder of its dependencies (dav1d, zlib) into its .pc files. It names
# this machine only, and ${libdir} already points there.
for pc in "$out"/lib/pkgconfig/*.pc; do
  sed -i.bak "s|-L$PWD/$tree/usr/local/lib ||g" "$pc" && rm "$pc.bak"
done
if grep -rl "$PWD" "$out/lib/pkgconfig"; then
  echo "::error::a .pc file of $platform still names $PWD" >&2
  exit 1
fi

write_build_info "$platform" > "$out/BUILD-INFO.txt"
( cd "$out" && find lib -type f | LC_ALL=C sort > MANIFEST.txt )

find "$out" -exec touch -h -t 200001010000 {} +
name="libmpv-kmp-tree-$platform.tar.gz"
# Sorted entries, fixed owner and no gzip timestamp: the same tree gives the same bytes.
( cd "$work" && find "$platform" -print | LC_ALL=C sort | tar -cf - --no-recursion --uid 0 --gid 0 -T - | gzip -n ) > "dist/$name"
( cd dist && shasum -a 256 "$name" > "$name.sha256" )
ls -l "dist/$name"
