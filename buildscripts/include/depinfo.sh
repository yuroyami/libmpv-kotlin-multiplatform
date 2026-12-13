#!/bin/bash -e

## Upstream versions. Every entry is a release tag; nothing tracks a branch.
## To bump: edit the version and its c_ or sha256_ line below, run ./download-deps.sh --refresh, run a full
## build, then CHANGELOG.md.
## GenerateBuildInfoTask reads the v_* lines, so the names below are part of the build contract.

v_ndk=30.0.16248370

v_mpv=0.42.0
v_ffmpeg=9.1
v_libass=0.17.5
v_libplacebo=7.387.0
v_dav1d=1.5.5
v_mbedtls=3.6.8
v_harfbuzz=15.2.0
v_freetype=2.15.0
v_fribidi=1.0.18
v_unibreak=8.0.1
v_lua=5.2.4
# FFmpeg's DASH demuxer and fontconfig's config parser.
v_libxml2=2.15.4
# Android and Linux only: libass's system font provider there.
v_fontconfig=2.18.4
# Linux trees only (buildall.sh --platform linux-*): the audio output of mpv there.
v_alsa=1.2.16.1
# Windows tree only: llvm-mingw has no zlib, which FFmpeg and mpv link.
v_zlib=1.4

## The commit of each pinned tag, and the SHA-256 of each pinned tarball. download-deps.sh refuses a source that
## does not match, so a moved tag or a replaced tarball cannot reach a release. A bump changes both lines.
## Read a commit with: git ls-remote <url> "refs/tags/<tag>^{}" (an annotated tag) or "refs/tags/<tag>".
c_mbedtls=82e69999f91126589a28b70dd75b69fbcabe2711
c_dav1d=6c7bee685677fd997a431302be4fea8ea4017606
c_ffmpeg=74e4393595cf2b5857f0da925c4e0dd74ea306e5
c_freetype2=37515cf56ba3349656049edbed89ffc6f6466f2d
c_fribidi=15393e4937aa95bcf865d92143735746aeb654fa
c_harfbuzz=ed51d202cfd0c29372d3ee056eb0dc715688a410
c_libxml2=96498992efa48d52b0e8b83058bd88dbdaf153c1
c_fontconfig=fbe1d59967aabb7b05e785c7a86704a1ece8fa6f
c_libass=4a05d8127f525943ebf45fdc6497c9e665947f0d
c_libplacebo=275f7dea27924cdd34ab2e6c20e448b6bc4fab65
c_alsa=a7babcb8e6361719bf18fa96f11354d125447500
c_zlib=99623ef7097352da7993ba614161fd6a311e046e
c_mpv=b0841e8c4d156b8403dc1876c4cbd9011eb583f3
sha256_unibreak=ac0dcc96c395bc86ff7f86f6b91d8b45bc8c39db775f3f1e73f947a11520737b
sha256_lua=b9e2e4aad6789b3b63a056d442f7b39f0ecfca3ae0f1fc0ae4e9614401b69f4b
sha256_llvm_mingw=98d340bbb8d46b09ad6886ffba88bd9d5415e131c316de48e6bd7647377446aa

## Build tools. Not part of BuildInfo.
# The Windows tree and its JNI library compile with llvm-mingw. Kotlin/Native's MinGW sysroot is
# from 2019 and lacks import libraries that mpv links, pathcch among them.
tool_llvm_mingw=20261117

## Dependency tree. buildall.sh builds a target's dependencies first, in this order.

dep_mbedtls=()
dep_dav1d=()
dep_libxml2=()
dep_ffmpeg=(mbedtls dav1d libxml2)
dep_freetype2=()
dep_fribidi=()
dep_harfbuzz=()
dep_unibreak=()
dep_fontconfig=(freetype2 libxml2)
# platforms.sh drops fontconfig for macOS, iOS and Windows, which have their own font provider.
dep_libass=(freetype2 fribidi harfbuzz unibreak fontconfig)
dep_lua=()
dep_alsa=()
dep_zlib=()
dep_libplacebo=()
dep_mpv=(ffmpeg libass lua libplacebo)
dep_jni=(mpv)

## The cache identity of everything below mpv. CI keys its prefix cache on this string, so a
## bump of any dependency invalidates it, and a bump of mpv alone does not.
prefix_id="ndk${v_ndk}-ffmpeg${v_ffmpeg}-libass${v_libass}-placebo${v_libplacebo}-dav1d${v_dav1d}-mbedtls${v_mbedtls}-harfbuzz${v_harfbuzz}-freetype${v_freetype}-fribidi${v_fribidi}-unibreak${v_unibreak}-lua${v_lua}-libxml2${v_libxml2}-fontconfig${v_fontconfig}"

## The cache identity of everything below mpv in a static platform tree (buildall.sh --platform), as
## prefix_id is for Android: the pins and every build tool pin, without the NDK.
tree_id="ffmpeg${v_ffmpeg}-libass${v_libass}-placebo${v_libplacebo}-dav1d${v_dav1d}-mbedtls${v_mbedtls}-harfbuzz${v_harfbuzz}-freetype${v_freetype}-fribidi${v_fribidi}-unibreak${v_unibreak}-lua${v_lua}-libxml2${v_libxml2}-fontconfig${v_fontconfig}-alsa${v_alsa}-zlib${v_zlib}-llvmmingw${tool_llvm_mingw}"
