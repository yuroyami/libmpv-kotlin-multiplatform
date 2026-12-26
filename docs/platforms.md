# Platforms

What works on each platform, and which test proves it. "Core tests" are the tests of `Mpv` in `libmpv-kmp`. CI runs them against a real mpv.

## Features

| Platform | Core and sound | Video in a native view | Video in Compose | Hardware decoding | Custom streams |
|---|---|---|---|---|---|
| Android | Device tests on API 21, 28 and 35 | `MpvView`, device tests | `MpvSurface` and `MpvCanvas`, device tests | MediaCodec, tested on a phone | Device tests |
| JVM on macOS arm64 | Core tests | `MpvView`, tested | `MpvCanvas`, tested | VideoToolbox is built in, not tested | Core tests |
| JVM on Linux x64 and arm64 | Core tests | `MpvView`, not tested | `MpvCanvas`, not tested | None | Core tests |
| JVM on Windows x64 | Core tests | `MpvView`, not tested | `MpvCanvas`, not tested | None | Core tests |
| macOS arm64 | Core tests | `MpvView`, tested | `MpvCanvas`, only its renderer is tested | VideoToolbox, tested on a Mac | Core tests |
| iOS simulator arm64 | Core tests | `MpvView`, compiled only | `MpvCanvas`, only its renderer is tested | VideoToolbox, not tested | Core tests |
| iOS arm64 | Compiled only | `MpvView`, compiled only | `MpvCanvas`, compiled only | VideoToolbox, not tested | Compiled only |

The core tests play to a null audio output, so they prove that sound decodes. They do not prove that a speaker plays it.

The tests behind the other cells: `MpvViewJvmTest`, `MpvViewMacosTest`, `MpvCanvasSceneTest` (the JVM), `PixelRendererTest` (macOS and the iOS simulator), `VideoToolboxTest` and `StreamProviderTest`. The Android device tests are in the `android-device-test` folder of each module.

Outside Android, the views and the canvas show pixel frames: mpv draws each frame on the CPU, and the app shows the picture. A hardware decoder there copies each frame back into system memory first.

There is no build for tvOS, the iOS simulator on Intel Macs, the JVM on Intel Macs or Windows arm64. Kotlin/Native has no Linux or Windows target here.

## Which artifact to add

| Your app | Artifact |
|---|---|
| Android with Compose | `libmpv-kmp-compose` |
| Android with views | `libmpv-kmp-view` |
| iOS with UIKit, macOS with AppKit, or a desktop app with Swing | `libmpv-kmp-view` |
| Compose Multiplatform on any platform | `libmpv-kmp-canvas` |
| Sound only, or your own renderer | `libmpv-kmp` |

A desktop JVM app also adds the natives artifact of each system it runs on: [Where the JVM finds the native library](getting-started.md#where-the-jvm-finds-the-native-library).

[Choosing a surface](choosing-a-surface.md) compares the ways to show video. [Getting started](getting-started.md) has the first steps.

## Licence of the native libraries

| Platform | Licence of the mpv build |
|---|---|
| Android | GPL-3.0-or-later |
| Every other platform | LGPL-3.0-or-later |

A closed-source app cannot ship the Android libraries. It can ship the others, if its users can relink the app against a changed mpv. The App Store makes that hard to offer, so read [Licensing](licensing.md) before you ship an iOS app.
