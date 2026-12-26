#!/bin/bash -e
set -eo pipefail  # also when run as "bash script.sh", which ignores the flags in the shebang

cd "$( dirname "${BASH_SOURCE[0]}" )"
. ./include/depinfo.sh
. ./include/platforms.sh

cleanbuild=0
nodeps=0
depsonly=0
target=
arch=arm64
platform=
licence=lgpl

getdeps () {
	varname="dep_${1//-/_}[*]"
	echo ${!varname}
}

loadarch () {
	unset CC CXX CPATH LIBRARY_PATH C_INCLUDE_PATH CPLUS_INCLUDE_PATH
	unset CFLAGS CXXFLAGS CPPFLAGS LDFLAGS

	# The lowest API level the libraries run on. BuildInfo.MIN_SDK and the AAR's minSdk say the same.
	local apilvl=21
	# ndk_triple: what the toolchain actually is
	# cc_triple: what Google pretends the toolchain is
	if [ "$1" == "armv7l" ]; then
		export ndk_suffix=
		export ndk_triple=arm-linux-androideabi
		cc_triple=armv7a-linux-androideabi$apilvl
		prefix_name=armv7l
	elif [ "$1" == "arm64" ]; then
		export ndk_suffix=-arm64
		export ndk_triple=aarch64-linux-android
		cc_triple=$ndk_triple$apilvl
		prefix_name=arm64
	elif [ "$1" == "x86" ]; then
		export ndk_suffix=-x86
		export ndk_triple=i686-linux-android
		cc_triple=$ndk_triple$apilvl
		prefix_name=x86
	elif [ "$1" == "x86_64" ]; then
		export ndk_suffix=-x64
		export ndk_triple=x86_64-linux-android
		cc_triple=$ndk_triple$apilvl
		prefix_name=x86_64
	else
		echo "Invalid architecture" >&2
		exit 1
	fi
	# The LGPL build is the default. The GPL build has its own folders, so the two never mix.
	local variant=
	[ "$licence" == "gpl" ] && variant=-gpl
	export prefix_dir="$PWD/prefix/$prefix_name$variant"
	export dir_suffix=$ndk_suffix$variant
	export host_triple=$ndk_triple
	export target_os=android link_mode=shared licence
	export CC=$cc_triple-clang
	export CXX=$cc_triple-clang++
	# 16 KB page alignment on every shared library, as Google's page-size guidance asks.
	export LDFLAGS="-Wl,-O1,--icf=safe -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384"
	export AR=llvm-ar
	export RANLIB=llvm-ranlib
}

setup_prefix () {
	if [ ! -d "$prefix_dir" ]; then
		mkdir -p "$prefix_dir"
		# enforce flat structure (/usr/local -> /)
		ln -s . "$prefix_dir/usr"
		ln -s . "$prefix_dir/local"
	fi

	local cpu_family=${ndk_triple%%-*}
	[ "$cpu_family" == "i686" ] && cpu_family=x86

	if ! command -v pkg-config >/dev/null; then
		echo "pkg-config not provided!"
		return 1
	fi

	# meson wants to be spoonfed this file, so create it ahead of time
	# also define: release build, static libs and no source downloads at runtime
	cat >"$prefix_dir/crossfile.tmp" <<CROSSFILE
[built-in options]
buildtype = 'release'
default_library = 'static'
wrap_mode = 'nodownload'
prefix = '/usr/local'
c_link_args = ['-Wl,--build-id=sha1']
cpp_link_args = ['-Wl,--build-id=sha1']
[binaries]
c = '$CC'
cpp = '$CXX'
ar = 'llvm-ar'
nm = 'llvm-nm'
strip = 'llvm-strip'
pkgconfig = 'pkg-config'
pkg-config = 'pkg-config'
[host_machine]
system = 'android'
cpu_family = '$cpu_family'
cpu = '${CC%%-*}'
endian = 'little'
CROSSFILE
	# also avoid rewriting it needlessly
	if cmp -s "$prefix_dir"/crossfile.{tmp,txt}; then
		rm "$prefix_dir/crossfile.tmp"
	else
		mv "$prefix_dir"/crossfile.{tmp,txt}
	fi
}

build () {
	if [ $1 != "jni" ] && [ ! -d deps/$1 ]; then
		printf >&2 '\e[1;31m%s\e[m\n' "Target $1 not found. Run ./download-deps.sh first."
		return 1
	fi
	if [ $nodeps -eq 0 ]; then
		printf >&2 '\e[1;34m%s\e[m\n' "Preparing $1..."
		local deps=$(getdeps $1)
		echo >&2 "Dependencies: $deps"
		for dep in $deps; do
			build $dep
		done
	fi
	printf >&2 '\e[1;34m%s\e[m\n' "Building $1..."
	if [ "$1" == "jni" ]; then
		pushd ..
		BUILDSCRIPT=buildscripts/scripts/jni.sh
	else
		pushd deps/$1
		BUILDSCRIPT=../../scripts/$1.sh
	fi
	[ $cleanbuild -eq 1 ] && $BUILDSCRIPT clean
	$BUILDSCRIPT build
	popd
}

usage () {
	printf '%s\n' \
		"Usage: buildall.sh [options] [target]" \
		"Builds the specified target (default: $target) and its dependencies" \
		"-n             Do not build dependencies" \
		"--deps-only    Build everything mpv needs, then stop (CI caches this)" \
		"--clean        Clean build dirs before compiling" \
		"--arch <arch>  Build for specified architecture (default: $arch; supported: armv7l, arm64, x86, x86_64)" \
		"--gpl          Build the GPL variant of the Android libraries. The default is LGPL" \
		"--platform <p> Build a static LGPL mpv tree instead (macos-arm64, ios-arm64, ios-simulator-arm64, ios-simulator-x64, tvos-arm64, tvos-simulator-arm64, linux-x64, linux-arm64, windows-x64). The default target is then mpv"
	exit 0
}

while [ $# -gt 0 ]; do
	case "$1" in
		--clean)
		cleanbuild=1
		;;
		-n|--no-deps)
		nodeps=1
		;;
		--deps-only)
		depsonly=1
		;;
		--arch)
		shift
		arch=$1
		;;
		--gpl)
		licence=gpl
		;;
		--platform)
		shift
		platform=$1
		;;
		-h|--help)
		usage
		;;
		-*)
		echo "Unknown flag $1" >&2
		exit 1
		;;
		*)
		target=$1
		;;
	esac
	shift
done

if [ -n "$platform" ]; then
	if [ "$licence" == "gpl" ]; then
		echo "--gpl is for the Android libraries. A platform tree is always LGPL." >&2
		exit 1
	fi
	loadplatform $platform
	setup_platform_prefix
	target=${target:-mpv}
	if [ "$target" == "jni" ]; then
		echo "A platform tree has no jni target: the toolchain links the desktop JNI library from the tree." >&2
		exit 1
	fi
else
	loadarch $arch
	setup_prefix
	target=${target:-jni}
fi

if [ $depsonly -eq 1 ]; then
	for dep in ${dep_mpv[@]}; do
		build $dep
	done
	exit 0
fi

build $target

exit 0
