# libmpv-kotlin-multiplatform

Prebuilt [mpv](https://mpv.io) for Kotlin Multiplatform: Android, iOS, macOS, and the desktop JVM on macOS, Linux and Windows. One dependency gives you libmpv, FFmpeg, libass, dav1d and the rest, already compiled, with a Kotlin API where every property, command and event has a type. Android shows video through the GPU. The other platforms show it in a native view or in a Compose canvas, drawn on the CPU for now.

[![Maven Central](https://img.shields.io/maven-central/v/io.github.yuroyami/libmpv-kmp?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.yuroyami/libmpv-kmp)
[![CI](https://img.shields.io/github/actions/workflow/status/yuroyami/libmpv-kotlin-multiplatform/ci.yml?label=CI)](https://github.com/yuroyami/libmpv-kotlin-multiplatform/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0%20wrapper%2C%20LGPL%20binaries-blue)](docs/licensing.md)

**[Documentation](https://yuroyami.github.io/libmpv-kotlin-multiplatform/)** · [API reference](https://yuroyami.github.io/libmpv-kotlin-multiplatform/api/) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md)

## What you get

- mpv 0.42.0 and FFmpeg 9.1, built for `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`, aligned to 16 KB pages.
- Subtitles through libass with the system fonts, AV1 through dav1d, DASH through libxml2, https through Mbed TLS with certificate checks on, scripts through Lua 5.2, and hardware decoding through MediaCodec.
- A Kotlin API with a type for every property, command and event. Errors come back as values, and events arrive as flows.
- Three ways to show the video: a native view on every platform (Android, UIKit, AppKit, AWT and Swing), `MpvSurface` for Compose on Android, iOS and the desktop JVM, and an experimental Compose canvas on every platform.
- `Mpv` and the typed API in common Kotlin code, for Android, the desktop JVM, macOS, iOS, tvOS, and Kotlin/Native on Linux and Windows.

The native libraries are built in public CI from pinned upstream versions. Each GitHub release carries the exact zips and static trees that the Maven Central artifacts are made from.

## Platforms

| Platform | What carries mpv | Licence | State |
|---|---|---|---|
| Android 5.0 and newer | `libmpv-kmp-android-natives`: nine libraries per ABI | LGPL-3.0-or-later (GPL up to 0.3.0) | Ready |
| Desktop JVM on macOS arm64, Linux x64, Linux arm64 and Windows x64 | `libmpv-kmp-<system>-natives`: `mpv_kmp_jni`, one file with mpv linked in | LGPL-3.0-or-later | Ready from the next release. CI runs the core tests on each. |
| iOS simulator x86_64, tvOS arm64, tvOS simulator arm64 | the `libmpv-kmp-native` klibs, with mpv linked in | LGPL-3.0-or-later | From the next release. Compiled in CI, not run on a device. `MpvView` shows the video. |
| macOS arm64, iOS simulator arm64 | the `libmpv-kmp-native` klibs, with mpv linked in | LGPL-3.0-or-later | Ready from the next release. CI runs the core tests on each. |
| iOS arm64 | the same klibs | LGPL-3.0-or-later | Built. A device test needs signing, which CI does not have. |

[Platforms](docs/platforms.md) lists the features of each platform and the test behind each one. The first steps are on one page per platform: [Android](docs/android.md), [iOS, tvOS and macOS](docs/apple.md), [the desktop JVM](docs/desktop-jvm.md), [Kotlin/Native on Linux and Windows](docs/kotlin-native.md), and [C and Swift](docs/c-and-swift.md).

The desktop and Apple artifacts link a static tree: a folder of static libraries for one platform, built in CI and attached to the release. Releases up to 0.3.0 carry no mpv outside Android. In a checkout on an arm64 Mac without trees, the JVM and macOS targets run against Homebrew's mpv (`brew install mpv`).

## Install

The artifacts are on Maven Central. Add the artifact that matches how you show video. Each one pulls in `libmpv-kmp` and the native libraries by itself.

With Gradle, in the app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("io.github.yuroyami:libmpv-kmp-compose:0.4.0")
}
```

With the Kotlin toolchain, in the app's `module.yaml`:

```yaml
dependencies:
  - io.github.yuroyami:libmpv-kmp-compose:0.4.0
```

In a Kotlin Multiplatform module, `libmpv-kmp` goes in the common dependencies (`commonMain`, or `dependencies:` in a toolchain module). The view, Compose and canvas artifacts build for the same platforms, so they can go in the common dependencies too. `MpvPlayer` and the `MpvOptions` overloads are Android only.

Versions 0.3.0 and older are not on Maven Central. They stay in the old repository at `https://yuroyami.github.io/maven`.

| Artifact | What it gives you | Min SDK |
|---|---|---|
| `libmpv-kmp-view` | `MpvView`, a native view, and `MpvOptions` on Android | 21 |
| `libmpv-kmp-compose` | `MpvSurface` and `MpvPlayer`, for Compose | 24 |
| `libmpv-kmp-canvas` | `MpvCanvas`, the experimental Compose canvas | 26 |
| `libmpv-kmp` | `Mpv` on its own, for apps that handle the surface themselves | 21 |

Your app needs compile SDK 35 or newer and Kotlin targeting JVM 11 or newer. Gradle does not check the compile SDK for you. You need no ProGuard rules on Android: the artifacts bring their own.

Apps in C, C++ or Swift can use the same mpv build without Kotlin: [mpv for C and Swift](docs/c-and-swift.md).

## Show a video

### Android View

`MpvView` is a normal View. It has the `(Context, AttributeSet)` constructor, so you can also put it in an XML layout. Either way, call `initialize` from code.

```kotlin
val view = MpvView(context)
view.initialize(MpvOptions())
view.playFile("https://example.com/video.mkv")

// When the screen goes away:
view.destroy()
```

`initialize` starts the core on the main thread, and on a slow device that takes long enough to freeze the picture and every key. To keep the start off the main thread, split it:

```kotlin
val prepared = withContext(Dispatchers.IO) { view.prepare(MpvOptions()) }
view.attach(prepared) // on the main thread
```

### Compose

`MpvSurface` hosts a native surface in Compose on Android, iOS and the desktop JVM. `rememberMpv` closes the core when it leaves the composition.

```kotlin
val mpv = rememberMpv { core -> core.setOption("keep-open", "yes").getOrThrow() }
MpvSurface(mpv, Modifier.fillMaxSize())
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }
```

If you want the View's helpers (`paused`, `seek`, `tracks`) in Compose, `MpvPlayer` wraps `MpvView`:

```kotlin
MpvPlayer(Modifier.fillMaxSize()) { view -> view.playFile(url) }
```

### Compose canvas (experimental)

`MpvCanvas` draws the video as a plain Compose image. You can rotate, blur, clip or capture it like any other drawing. On Android it costs one extra GPU pass per frame, plus a CPU copy on API 26 to 30. On the desktop JVM, macOS and iOS, mpv's software renderer draws each frame on the CPU, which is much slower.

```kotlin
val mpv = rememberMpv(MpvOptions.forCanvas())   // Android: rememberMpv comes from libmpv-kmp-compose
val renderer = rememberMpvRenderer(mpv)
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }
MpvCanvas(renderer, Modifier.fillMaxSize().graphicsLayer { rotationZ = 15f })
```

It is experimental because nobody has measured it on a real phone yet. [The Compose canvas](docs/compose-canvas.md) has what has been measured so far.

### Which one to pick

| You want | Use |
|---|---|
| A full-screen player with the lowest battery use | `MpvView` or `MpvSurface` as they are (`SurfaceType.Surface`) |
| Video in a scrolling list, with rounded corners, animated, or under a blur | `MpvView` or `MpvSurface` with `SurfaceType.Texture` |
| Video that Compose transforms like any image | `MpvCanvas` |

[Choosing a surface](docs/choosing-a-surface.md) compares them in detail.

## The Kotlin API

`Mpv` is one mpv core. The views drive it for you, and you can also use it directly:

```kotlin
mpv[MpvProperties.Pause] = true
val duration = mpv[MpvProperties.Duration].getOrNull()
mpv.command(MpvCommands.seek(10.0))
mpv.playback.collect { state -> showStatus(state.status, state.positionSeconds) }
```

| What you want | Call |
|---|---|
| Start and stop a core | `Mpv.create(context)` on Android, `Mpv.create()` elsewhere, then `initialize()`, `close()`, or `use { }` |
| Give mpv a window (Android) | `attachSurface(surface)`, `detachSurface()` |
| Read or write a property | `mpv[MpvProperties.Duration].getOrNull()`, `mpv[MpvProperties.Pause] = true` |
| Set an option before init | `setOption(MpvProperties.Hwdec, HwdecMode.Auto)` |
| Run a command | `command(MpvCommands.seek(10.0))`, `commandAsync(...)` |
| Watch one property | `observe(MpvProperties.TimePos).collect { }` |
| Receive events | `events.filterIsInstance<MpvEvent.EndFile>().collect { }` |
| Follow playback | `playback.collect { it.status }` |
| Receive mpv's log | `requestLogMessages(MpvLogLevel.Info)`, then `logs.collect { }` |
| Rewrite a URL before it opens | `hook("on_load") { }` |
| Feed mpv your own bytes | `addStreamProtocol("content", ContentResolverStreamProvider(context))` |
| Ask what is inside | `BuildInfo.MPV`, `BuildInfo.FFMPEG`, `BuildInfo.ABIS` |

`Mpv.create(context)`, `attachSurface`, `detachSurface`, `attachedSurface` and `addStreamProtocol` are extension functions. Outside the package `io.github.yuroyami.libmpv`, each one needs an import, for example `import io.github.yuroyami.libmpv.create`.

The catalogs cover 399 properties and 71 commands. Anything missing from them still works by name: `mpv.getNode("some-property")`, `mpv.command(MpvCommand.of("some-command", "arg"))`. The [mpv manual](https://mpv.io/manual/stable/) documents every property, option and command. [The typed API](docs/typed-api.md) covers hooks, streams and the rest.

### Coming from mpv-android or 0.1.0

`MPVLib`, the mpv-android style API, is still here. It is deprecated and calls `Mpv` underneath, but it behaves as it did in 0.1.0. A 0.1.0 app updates by changing the version number.

## What your app has to add

- The `INTERNET` permission, to play network streams. The library declares no permissions.

Nothing else. Every core checks https certificates against the certificate authorities the platform trusts, and libass reads the system fonts for subtitles. [Getting started](docs/getting-started.md) explains both, how to change them, and the order of calls when you drive `Mpv` yourself.

## Limits

- The native libraries are LGPL-3.0-or-later, so an app that ships them must let its users replace them. On Android they are separate files. The desktop and Apple libraries are linked statically, so users must be able to relink the app. On Android, versions up to 0.3.0 are GPL. [Licensing](docs/licensing.md) explains the duties and the GPL variant for Android.
- The Android native libraries are about 59 MB. Each ABI adds 31 to 41 MB to an APK before compression, so ship an app bundle: each phone then downloads only its own ABI.
- `libc++_shared.so` comes inside. If another dependency ships one too, the build stops with a merge error. That error protects you, because libmpv crashes at load with an older libc++. If you must choose one, `packaging { jniLibs { pickFirsts += "**/libc++_shared.so" } }` does it, and the copy that wins must come from NDK r29 or newer.
- Rotation restarts playback, unless the activity declares `android:configChanges="orientation|screenSize|screenLayout|keyboardHidden"` or the core lives somewhere that outlives the activity.
- The deprecated `MPVLib` allows one core per process. `Mpv` has no such limit.
- On the desktop JVM, macOS and iOS, `MpvCanvas` shows frames that mpv draws on the CPU. `MpvView` and `MpvSurface` draw with the GPU on macOS, iOS and Linux with X11, and fall back to the CPU elsewhere. Compose on native macOS cannot host `MpvSurface`.
- For an https URL with an IP address instead of a host name, only the certificate chain is checked, not the name. FFmpeg gives Mbed TLS no name for an IP address.
- On Linux, the JNI library needs `libatomic.so.1`, `libz.so.1` and `libstdc++.so.6` from the system. Most desktop distributions have them; on Debian and Ubuntu, a minimal install may need the `libatomic1` package. Audio goes through ALSA and reads the system's ALSA configuration and plugins, so PulseAudio and PipeWire work through their ALSA plugins.

## What is inside

Every platform has an LGPL build of the same versions: mpv with `-Dgpl=false`, and FFmpeg without `--enable-gpl`. `libmpv-kmp-android-natives-gpl` holds a GPL build for Android apps that need [the GPL-only parts](docs/gpl-only-parts.txt).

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

FFmpeg has its decoders, demuxers and MediaCodec hardware decoding. It has no encoders or muxers, except the few that mpv's screenshots and cache dumps use.

The libraries in the published artifacts are stripped. Every release page also has a `libmpv-kmp-symbols-<abi>.zip` with the unstripped copies (`libmpvkt-symbols-<abi>.zip` for 0.3.0), which carry the same build ids. Give them to your crash reporter, or read a crash with `ndk-stack -sym <unzipped>/<abi>`. The NDK keeps the unstripped `libc++_shared.so` itself.

## Building the natives yourself

You do not have to. Every release page has the native zips, the static trees, and the mpv, FFmpeg and alsa-lib source code they were built from. To change a build flag or a version, follow [Building the natives](docs/building-natives.md). You need an NDK (Android) or an arm64 Mac with Xcode (the trees), meson, ninja and autotools, and between ten minutes and an hour per ABI or tree.

## License

The Kotlin code, the JNI code and the build scripts are Apache-2.0. The native libraries keep their own licenses. Together they are LGPL-3.0-or-later, and GPL-3.0-or-later in the GPL variant for Android. `MPVLib.kt` and the JNI code come from [mpv-android](https://github.com/mpv-android/mpv-android), which is MIT. [NOTICE](NOTICE) lists everything.
