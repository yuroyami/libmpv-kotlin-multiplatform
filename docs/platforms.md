# Platforms

What works on each platform, and which test proves it. "Core tests" are the tests of `Mpv` in `libmpv-kmp`. CI runs them against a real mpv.

## Features

| Platform | Core and sound | Video in a native view | Video in Compose | Hardware decoding | Custom streams |
|---|---|---|---|---|---|
| Android | Device tests on API 21, 28 and 35 | `MpvView`, device tests | `MpvSurface` and `MpvCanvas`, device tests | MediaCodec, tested on a phone | Device tests |
| JVM on macOS arm64 | Core tests | `MpvView`, tested | `MpvSurface` and `MpvCanvas`, tested | VideoToolbox, tested on a Mac | Core tests |
| JVM on Linux x64 and arm64 | Core tests | `MpvView`, not tested | `MpvSurface` and `MpvCanvas`, not tested | None | Core tests |
| JVM on Windows x64 | Core tests | `MpvView`, not tested | `MpvSurface` and `MpvCanvas`, not tested | Direct3D 11 with a copy, not tested on a GPU | Core tests |
| macOS arm64 | Core tests | `MpvView`, tested | `MpvCanvas`, only its renderer is tested | VideoToolbox, tested on a Mac | Core tests |
| Kotlin/Native on Linux x64 and arm64 | Core tests | None. Draw with `MpvRenderContext` yourself | None | None | Core tests |
| Kotlin/Native on Windows x64 | Core tests | None. Draw with `MpvRenderContext` yourself | None | None | Core tests |
| iOS simulator arm64 | Core tests | `MpvView`, tested | `MpvSurface`, tested. `MpvCanvas`, only its renderer is tested | VideoToolbox, not tested | Core tests |
| iOS simulator x86_64 | Compiled only | `MpvView`, compiled only | None | None | Compiled only |
| tvOS simulator arm64 | Compiled, and tested when the CI runner has the simulator | `MpvView`, as the core | None | VideoToolbox, not tested | As the core |
| tvOS arm64 | Compiled only | `MpvView`, compiled only | None | VideoToolbox, not tested | Compiled only |
| iOS arm64 | Compiled only | `MpvView`, compiled only | `MpvSurface` and `MpvCanvas`, compiled only | VideoToolbox, not tested | Compiled only |

The core tests play to a null audio output, so they prove that sound decodes. They do not prove that a speaker plays it. On Linux, CI also plays a tone through PulseAudio and through PipeWire, and checks that the sound server receives it.

The tests behind the other cells: `MpvViewJvmTest`, `MpvViewMacosTest`, `MpvViewIosTest`, `MpvSurfaceJvmTest`, `MpvSurfaceIosTest`, `OpenGlRenderTest`, `HardwareDecodingTest`, `MpvCanvasSceneTest` (the JVM), `PixelRendererTest` (macOS and the iOS simulator), `VideoToolboxTest` and `StreamProviderTest`. The Android device tests are in the `android-device-test` folder of each module.

Outside Android, `MpvCanvas` shows pixel frames: mpv draws each frame on the CPU, and the app shows the picture. `MpvView` and `MpvSurface` draw with OpenGL on macOS, iOS and Linux with X11, and show pixel frames elsewhere: [How MpvView draws](choosing-a-surface.md#how-mpvview-draws-outside-android). A hardware decoder copies each frame back into system memory first. Only iOS can show a VideoToolbox frame through OpenGL ES with no copy, and that was not tested on a device yet.

The macOS machines of CI can have no OpenGL. The tests then check that the view falls back to pixel frames. On a real Mac, the same tests require OpenGL, and they pass on a MacBook Air M2.

Nobody has heard sound on an Apple TV yet. The tvOS build uses the `audiounit` output of mpv, as iOS does.

There is no build for the JVM on Intel Macs or Windows arm64.

## Which artifact to add

| Your app | Artifact |
|---|---|
| Compose on Android, iOS or the desktop | `libmpv-kmp-compose` |
| Android with views | `libmpv-kmp-view` |
| iOS or tvOS with UIKit, macOS with AppKit, or a desktop app with Swing | `libmpv-kmp-view` |
| Compose Multiplatform on any platform | `libmpv-kmp-canvas` |
| Sound only, or your own renderer | `libmpv-kmp` |

Then follow the page of your platform: [Android](android.md), [iOS, tvOS and macOS](apple.md), [the desktop JVM](desktop-jvm.md), [Kotlin/Native on Linux and Windows](kotlin-native.md), or [C and Swift](c-and-swift.md).

## Size

The files that carry mpv, from a build of December 2026. An app grows by less than a klib, because the linker leaves out the code that the app does not use.

| File | Size |
|---|---|
| Android, one ABI (arm64-v8a), compressed | 15 MB |
| Natives jar for the JVM: macOS arm64, Linux arm64, Linux x64, Windows x64 | 13, 15, 16 and 16 MB |
| The mpv klib of one Apple target | 58 to 61 MB |
| The mpv klib of `linuxArm64` and `linuxX64` | 66 and 70 MB |
| Shared library for C, one platform | 12 to 16 MB |
| `Libmpv.xcframework.zip`, all six Apple platforms | 74 MB |
| `LibmpvKmp.xcframework.zip`, all six Apple platforms | 90 MB |

[Choosing a surface](choosing-a-surface.md) compares the ways to show video. [Getting started](getting-started.md) has the first steps.

## Licence of the native libraries

The mpv build is LGPL-3.0-or-later on every platform. A closed-source app can ship it, if its users can replace mpv. On Android the libraries are separate files, so they can. On the desktop JVM and the Apple platforms, users must be able to relink the app against a changed mpv. The App Store makes that hard to offer, so read [Licensing](licensing.md) before you ship an iOS app.

For Android there is also a GPL build with a few more FFmpeg filters: [The GPL variant for Android](licensing.md#the-gpl-variant-for-android).
