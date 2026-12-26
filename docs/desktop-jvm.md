# The desktop JVM

mpv for Swing, AWT and Compose Desktop apps on macOS (Apple silicon), Linux (x64 and arm64) and Windows (x64). [Platforms](platforms.md) says what is tested on each.

## The dependencies

One artifact for the API, and one with mpv for each system that your app runs on:

```kotlin
dependencies {
    implementation("io.github.yuroyami:libmpv-kmp-view:0.4.0")            // or libmpv-kmp-compose
    runtimeOnly("io.github.yuroyami:libmpv-kmp-macos-arm64-natives:0.4.0")
    runtimeOnly("io.github.yuroyami:libmpv-kmp-windows-x64-natives:0.4.0")
}
```

On macOS and Linux, mpv draws with the GPU only if you also add `io.github.yuroyami:kitecanvas-surface-natives-<system>`: [How MpvView draws](choosing-a-surface.md#how-mpvview-draws-outside-android).

## Play a video

In Swing or AWT, `MpvView` is a component. Use it on the AWT event thread:

```kotlin
val mpv = Mpv.create().apply { initialize().getOrThrow() }
frame.add(MpvView(mpv))
mpv.command(MpvCommands.loadFile(path))
```

In Compose Desktop, `MpvSurface` hosts the same view:

```kotlin
val mpv = rememberMpv { core -> core.setOption("hwdec", "auto-copy").getOrThrow() }
MpvSurface(mpv, Modifier.fillMaxSize())
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(path)) }
```

`sample-desktop` is a complete program. `./kotlin run -m sample-desktop -- <file>` plays a file in a window. With `--console` before the file, it opens no window and prints every change of the playback state.

## Where the JVM finds the native library

The JNI library is `mpv_kmp_jni`. On the JVM, the library tries three places, in this order:

1. The file that the system property `libmpv-kmp.jni.path` names, for example `-Dlibmpv-kmp.jni.path=/opt/app/libmpv_kmp_jni.so`.
2. `System.loadLibrary("mpv_kmp_jni")`, which searches `java.library.path`. Use this when a packager ships its own copy.
3. The copy of a natives artifact on the class path, under `libmpv-kmp-native/<platform>/`. The library extracts it to a temporary folder first.

`libmpv-kmp` does not bring a natives artifact by itself, so your app does not carry the libraries of systems it never runs on. Add the ones you need, in the version of `libmpv-kmp`:

| System | Artifact | Size of the jar |
|---|---|---|
| macOS on Apple silicon | `io.github.yuroyami:libmpv-kmp-macos-arm64-natives` | 13 MB |
| Linux x64 | `io.github.yuroyami:libmpv-kmp-linux-x64-natives` | 16 MB |
| Linux arm64 | `io.github.yuroyami:libmpv-kmp-linux-arm64-natives` | 15 MB |
| Windows x64 | `io.github.yuroyami:libmpv-kmp-windows-x64-natives` | 16 MB |

Without one, the first use of mpv fails with an error that names the artifact for the system. On a system without an artifact, an Intel Mac for example, the error names the platform and both overrides.

On Linux, the library needs `libatomic.so.1`, `libz.so.1` and `libstdc++.so.6` from the system; a minimal Debian or Ubuntu install may need the `libatomic1` package. Audio goes through ALSA, with the system's ALSA configuration, so PulseAudio and PipeWire play through their ALSA plugins. On Windows, the library needs only system DLLs, and the Universal C Runtime that Windows 10 and newer include.

## A shrunk desktop release build

The C++ code finds `MpvNative` and the stream types by name. Compose Desktop shrinks a release build with ProGuard by default, so keep them with these rules. They are the rules that the Android artifacts bring by themselves:

```
-keepclasseswithmembernames,includedescriptorclasses class io.github.yuroyami.libmpv.jni.MpvNative { native <methods>; }
-keep interface io.github.yuroyami.libmpv.stream.MpvStreamProvider { *; }
-keep interface io.github.yuroyami.libmpv.stream.MpvStream { *; }
-keep class * implements io.github.yuroyami.libmpv.stream.MpvStream { public <methods>; }
-keep class * implements io.github.yuroyami.libmpv.stream.MpvStreamProvider { public <methods>; }
```

## The numeric locale

mpv refuses to create a core unless the C numeric locale is `C`. A desktop JVM starts with the user's locale, which writes numbers with a decimal comma in German or French, for example. `Mpv.create()` therefore sets the numeric locale to `C` for the whole process before every core. Native code of your own that formats numbers through C sees that change.

## Ship it

[Packaging a desktop app](desktop-packaging.md) shows `jpackage`, Compose Desktop and signing. The library is LGPL and linked statically, so read [Licensing](licensing.md) too.
