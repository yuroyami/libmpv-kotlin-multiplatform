#!/bin/bash -e
set -eo pipefail  # also when run as "bash script.sh", which ignores the flags in the shebang

. ../../include/path.sh

build=_build$dir_suffix

if [ "$1" == "build" ]; then
	true
elif [ "$1" == "clean" ]; then
	rm -rf $build
	exit 0
else
	exit 255
fi

cc=$CC # kept for the macOS helper below
unset CC CXX # meson wants these unset

if [ "$target_os" == "android" ]; then
	opts=(
		--default-library shared
		-Diconv=disabled -Dlua=enabled
		-Dlibmpv=true -Dcplayer=false
		-Dlibavdevice=disabled -Dmanpage-build=disabled
		-Dgpl=$([ "$licence" == "gpl" ] && echo true || echo false)
	)
else
	# Every optional feature is off unless named here, so a library this Mac has never reaches the tree.
	# plain-gl is the OpenGL renderer of the render API, with no window code. It needs no library.
	opts=(
		--default-library static
		--auto-features=disabled
		-Dgpl=false -Dlibmpv=true -Dcplayer=false
		-Dzlib=enabled -Dvector=enabled
		-Dgl=enabled -Dplain-gl=enabled
	)
	case "$target_os" in
		macos) opts+=(-Dlua=enabled -Dcoreaudio=enabled) ;;
		ios*|tvos*) opts+=(-Daudiounit=enabled -Dios-gl=enabled) ;;
		linux) opts+=(-Dlua=enabled -Dalsa=enabled) ;;
		windows)
			opts+=(-Dlua=enabled -Dwasapi=enabled -Dwin32-threads=enabled -Dd3d-hwaccel=enabled)
			# mpv looks for this symbol in the Windows headers only when its Direct3D output is on. Without the
			# answer, vf_d3d11vpp.c defines the symbol a second time (mpv 0.42.0).
			opts+=(-Dc_args=-DHAVE_DXGI_DEBUG_D3D11=1)
			;;
	esac
fi

meson setup $build --cross-file "$prefix_dir"/crossfile.txt "${opts[@]}"

ninja -C $build -j$cores
if [ "$link_mode" == "shared" ] && [ -f $build/libmpv.a ]; then
	echo >&2 "Meson fucked up, forcing rebuild."
	$0 clean
	exec $0 build
fi
# ao_coreaudio calls cfstr_from_cstr, which mpv compiles only with cocoa, and cocoa needs Swift.
# The helper is plain CoreFoundation C, so it goes into libmpv.a here instead.
if [ "$target_os" == "macos" ]; then
	$cc $CFLAGS -I$build -I. -c osdep/utils-mac.c -o $build/utils-mac.o
	$AR rs $build/libmpv.a $build/utils-mac.o
fi
# vf_d3d11vpp.c calls a helper that mpv compiles only with its Direct3D output, which needs shaderc and SPIRV-Cross.
if [ "$target_os" == "windows" ]; then
	$cc $CFLAGS -DHAVE_DXGI_DEBUG_D3D11=1 -D_WIN32_WINNT=0x0A00 -DWINVER=0x0A00 -DUNICODE -DCOBJMACROS -DINITGUID -U__STRICT_ANSI__ \
		-I$build -I. -Iinclude $(pkg-config --cflags libplacebo libavutil) \
		-c video/out/gpu/d3d11_helpers.c -o $build/d3d11_helpers.o
	$AR rs $build/libmpv.a $build/d3d11_helpers.o
fi
DESTDIR="$prefix_dir" ninja -C $build install

# ao_audiounit uses AVAudioSession, but mpv's audiounit dependency names no AVFoundation, so a static
# link outside Xcode fails. The same holds for ios-gl, which shows a VideoToolbox frame through OpenGL ES with no copy.
# The frameworks go into mpv.pc, as libplacebo.sh adds its C++ library.
if [[ "$target_os" == ios* || "$target_os" == tvos* ]]; then
	${SED:-sed} '/^Libs:/ s|$| -framework AVFoundation -framework OpenGLES -framework CoreVideo|' "$prefix_dir/lib/pkgconfig/mpv.pc" -i
fi
