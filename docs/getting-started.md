# Getting started

## The dependency

The artifacts are on Maven Central. With Gradle, in the app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("io.github.yuroyami:libmpv-kmp:0.4.0")
    // Only what the app draws with:
    implementation("io.github.yuroyami:libmpv-kmp-view:0.4.0")      // MpvView, MpvOptions
    implementation("io.github.yuroyami:libmpv-kmp-compose:0.4.0")   // MpvSurface, MpvPlayer
}
```

With the Kotlin toolchain, in the app's `module.yaml`:

```yaml
dependencies:
  - io.github.yuroyami:libmpv-kmp:0.4.0
  - io.github.yuroyami:libmpv-kmp-view:0.4.0
```

Versions 0.3.0 and older are not on Maven Central. They stay in the old repository at `https://yuroyami.github.io/maven`.

Minimum SDK 21, and 26 for `libmpv-kmp-canvas`. The app needs compile SDK 35 or newer, and Kotlin targeting JVM 11 or newer. Gradle does not check the compile SDK for you. [Platforms](platforms.md) lists the other platforms of each artifact.

An app that plays network streams declares `<uses-permission android:name="android.permission.INTERNET" />`; the library declares no permission of its own. Rotation recreates an activity, and a recreated activity closes its core, so playback starts over. Declare `android:configChanges="orientation|screenSize|screenLayout|keyboardHidden"` on the player activity, as the sample does, or keep the core somewhere that outlives the activity.

## The call order

`MpvView` and `MpvSurface` do the surface steps for you (see [Choosing a surface](choosing-a-surface.md)). This is what they do:

1. `val mpv = Mpv.create(applicationContext)`.
2. Options through `mpv.setOption(...)`, `vo=null` among them: `null` always opens, so a file loaded before the surface keeps its video. Options are read at `initialize`; after that, change behaviour through properties. `MpvOptions(...).start(mpv)` sets the ones below, initialises the core, and applies a profile that your `mpv.conf` defines, in one call. It throws an `MpvException` that names any option mpv refuses.
3. `mpv.initialize().getOrThrow()`.
4. When a `Surface` exists: `mpv.attachSurface(surface)`, which sets `wid`, `force-window=yes` and `vo=gpu`, then the size through `mpv[MpvProperties.AndroidSurfaceSize] = "${w}x$h"`.
5. `mpv.command(MpvCommands.loadFile(pathOrUrl))`. This works before the surface exists too.
6. Before the surface is destroyed: `mpv.detachSurface()`.
7. `mpv.close()`. It waits for calls still running on other threads, then for mpv to stop, which a stuck stream can make slow, so call it off the main thread.

The deprecated `MPVLib` follows the same order with its own calls; `sample/src/main/kotlin/io/github/yuroyami/libmpv/sample/MainActivity.kt` is that list as code.

## Options a phone player sets

`MpvOptions` sets all of these by default.

| Option | Value | Why |
|---|---|---|
| `vo` | `null` at start, `gpu` once a surface exists | `null` always opens. `gpu` is the OpenGL ES renderer; `gpu-next` also works and uses libplacebo's newer path. |
| `gpu-context` | `android` | Render into an Android surface. |
| `opengl-es` | `yes` | The context is GLES. |
| `hwdec` | `auto` | MediaCodec when the codec allows it, software otherwise. |
| `ao` | `audiotrack,opensles` | AudioTrack first, OpenSL ES as the fallback. |
| `force-window` | `no` until a surface exists | mpv aborts if asked for a window it cannot create. |

## Certificates and fonts

You do not supply either. Every core does both by itself, on every platform.

**https certificates.** Every new core starts with `tls-verify=yes`, so an https stream with a bad certificate does not play. Mbed TLS, mpv's TLS library here, cannot read the platform's trust store, so the core gets the trusted certificate authorities as a PEM file in `tls-ca-file`:

| Platform | The certificate authorities |
|---|---|
| Android | The app's own: its network security config, or the system store when it has none. Written to `noBackupFilesDir`. |
| Desktop JVM | The JVM's default trust store (`cacerts`). Written to a temporary file that only your user can read. |
| macOS, iOS | Mozilla's list, from curl, built into the library. `scripts/update-ca-bundle.sh` refreshes it before a release. |

To trust other authorities, set `tls-ca-file` to your own PEM file before `initialize` (`MpvOptions(tlsCaFile = ...)`). To accept any server, set `tls-verify=no` (`MpvOptions(tlsVerify = false)`). An `mpv.conf` read at `initialize` wins over both. Warning: for an https URL with an IP address instead of a host name, only the certificate chain is checked, not the name. FFmpeg gives Mbed TLS no name for an IP address, so any certificate from a trusted authority passes. Use host names for https.

**Subtitle fonts.** libass reads the system fonts: fontconfig on Android and Linux, CoreText on macOS and iOS, DirectWrite on Windows. A character that the subtitle's own font lacks comes from another system font that has it. On Android, `Mpv.create(context)` writes a `fonts.conf` that names `/system/fonts` and sets `FONTCONFIG_FILE` to it, unless your app set that variable first. The first file with subtitles builds fontconfig's cache in the app's cache folder, which takes a moment once.

## Reading state

`mpv.observe(MpvProperties.TimePos)` is a flow of every change of `time-pos`, and `mpv.events` is a flow of file loaded, end of file, seek and the rest; [The typed API](typed-api.md) shows both. `mpv.playback` reduces twelve properties to one state for a player screen. Collect the flows on whatever dispatcher suits you. `MPVLib`'s observers get their callbacks on the core's event thread, in mpv's order, as in 0.1.0.

`mpv.getString("mpv-version")` and `mpv.getString("ffmpeg-version")` say what is running. `BuildInfo` says the same before `create`.

## The first steps on each platform

The core API is the same everywhere. The dependency, the way to show video and the files to ship differ:

- [Android](android.md)
- [iOS, tvOS and macOS](apple.md)
- [The desktop JVM](desktop-jvm.md)
- [Kotlin/Native on Linux and Windows](kotlin-native.md)
- [C and Swift](c-and-swift.md)

Outside Android, `Mpv.create()` takes no context. On Android, call `Mpv.create(context)` once first. Until then, `Mpv.create()` throws an `IllegalStateException` that says so.

In a Kotlin Multiplatform project, declare `libmpv-kmp` in `commonMain.dependencies`, or under `dependencies:` in a toolchain module. Releases up to 0.3.0 work on Android only.
