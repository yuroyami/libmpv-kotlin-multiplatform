# libmpv-kmp

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="art/readme/hero-dark.svg">
    <img src="art/readme/hero-light.svg" width="960" alt="libmpv-kmp, mpv for Kotlin Multiplatform. The mpv logo plays and pauses when one Kotlin property changes.">
  </picture>
</p>

A media player library for Kotlin Multiplatform, powered by [mpv](https://mpv.io). It ships mpv 0.42.0 and FFmpeg 9.1, already compiled, and controls them from Kotlin.

[Documentation](https://yuroyami.github.io/libmpv-kotlin-multiplatform/) · [API reference](https://yuroyami.github.io/libmpv-kotlin-multiplatform/api/) · [Changelog](CHANGELOG.md)

> [!NOTE]
> This page describes 0.4.0, which is not released yet. It will be the first version on Maven Central. Until then, [0.3.0](https://github.com/yuroyami/libmpv-kotlin-multiplatform/releases/tag/v0.3.0) is the latest version. It is for Android only.

## Install

```kotlin
implementation("io.github.yuroyami:libmpv-kmp-compose:0.4.0")
```

This one is for Compose. For native views, use `libmpv-kmp-view`. For the player without a picture, use `libmpv-kmp`. Each one brings mpv with it.

[Getting started](docs/getting-started.md) has the Kotlin Toolchain lines, the minimum SDKs and the Android permission for network video.

## Show a video

In Compose, on Android, iOS and the desktop:

```kotlin
val mpv = rememberMpv { }
MpvSurface(mpv, Modifier.fillMaxSize())
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }
```

In an Android View:

```kotlin
val view = MpvView(context)
view.initialize(MpvOptions())
view.playFile(url)
```

[Choosing a surface](docs/choosing-a-surface.md) also covers UIKit, AppKit, Swing and an experimental Compose canvas.

## Control it

```kotlin
mpv[MpvProperties.Pause] = true
mpv[MpvProperties.Speed] = 1.5
mpv.command(MpvCommands.seek(10.0))
mpv.playback.collect { state -> showStatus(state.status, state.positionSeconds) }
```

399 properties and 71 commands of mpv have a Kotlin type. You can call the others by name. [The typed API](docs/typed-api.md) covers events, logs, hooks and your own streams.

## Platforms

| Platform | State in 0.4.0 |
|---|---|
| [Android](docs/android.md) 5.0 and newer | Tested on devices |
| [Desktop JVM](docs/desktop-jvm.md) on macOS arm64, Windows x64, Linux x64 and arm64 | The player is tested on each. The picture is tested on macOS only |
| [macOS](docs/apple.md) arm64 | Tested |
| [iOS](docs/apple.md) | Tested on the simulator, not on an iPhone |
| [tvOS](docs/apple.md) | It compiles. Not tested on an Apple TV |
| [Kotlin/Native on Linux and Windows](docs/kotlin-native.md) | The player is tested. You draw the picture yourself |

[Platforms](docs/platforms.md) names the test behind each feature. Apps in [C and Swift](docs/c-and-swift.md) can use the same mpv build.

## Before you ship

- The native libraries are LGPL-3.0-or-later. Your users must be able to replace mpv in your app. [Licensing](docs/licensing.md) explains how, and why this is hard on the App Store.
- mpv adds about 15 MB to the Android download of one phone. Ship an app bundle, so each phone gets only its own build.

<details>
<summary><b>The libraries inside, with versions and licenses</b></summary>

| Library | Version | License |
|---|---|---|
| mpv | 0.42.0 | LGPL-2.1-or-later |
| FFmpeg | 9.1, with `--enable-version3` | LGPL-3.0-or-later |
| libass | 0.17.5 | ISC |
| libplacebo | 7.387.0 | LGPL-2.1-or-later |
| dav1d | 1.5.5 | BSD-2-Clause |
| Mbed TLS | 3.6.8 | Apache-2.0 |
| HarfBuzz | 15.2.0 | MIT |
| FreeType | 2.15.0 | FTL |
| FriBidi | 1.0.18 | LGPL-2.1-or-later |
| libunibreak | 8.0.1 | zlib |
| Lua | 5.2.4 | MIT |
| libxml2 | 2.15.4 | MIT |
| fontconfig | 2.18.4, Android and Linux only | MIT |
| alsa-lib | 1.2.16.1, Linux trees only | LGPL-2.1-or-later |
| zlib | 1.4, Windows tree only | zlib |
| Android NDK | 30.0.16248370, API 21 | |
| llvm-mingw | 20261117, Windows tree only | Apache-2.0 with LLVM exception (runtime) |

</details>

## Contributing

[CONTRIBUTING.md](CONTRIBUTING.md) has the rules, and [Building the natives](docs/building-natives.md) shows how to change a version or a build flag of mpv.

## License

The Kotlin and JNI code is [Apache-2.0](LICENSE). Parts of it come from [mpv-android](https://github.com/mpv-android/mpv-android), which is MIT. [NOTICE](NOTICE) lists everything.
