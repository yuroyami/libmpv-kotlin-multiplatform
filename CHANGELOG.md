# Changelog

All notable changes to libmpv-kotlin-multiplatform (named libmpvKt up to 0.3.0) are documented here.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html). The library is pre-1.0: a minor version may change the public API, and this file says so when it happens.

## [Unreleased]

- **The Android native libraries are now an LGPL build.** An app with a closed source can ship them, if it follows the LGPL. The default build no longer has FFmpeg's GPL filters, such as `eq`, `hqdn3d`, `cropdetect` and `delogo`, a few rare game audio decoders, and mpv's DVB input. If you use one of them, switch to the new `libmpv-kmp-android-natives-gpl`, which is GPL-3.0-or-later as before. `docs/licensing.md` has the rule for Gradle, and `docs/gpl-only-parts.txt` has the full list. (#9)
- `MpvRenderer.maxFramePixels` limits the size of the frames of `MpvCanvas`, and so their memory. The canvas scales smaller frames up. By default there is no limit. `docs/compose-canvas.md` counts the memory of each path. (#95)
- `MpvRenderContext.createOpenGl` and `renderToFramebuffer` are new: mpv draws into a framebuffer of an OpenGL context of the app. The builds for macOS, iOS, Linux and Windows now contain mpv's OpenGL renderer. (#152, #168)
- `MpvView` on macOS, iOS and the desktop JVM draws with OpenGL, and changes to pixel frames when OpenGL does not start. `MpvViewStats.renderer` names the active renderer. The JVM needs `kitecanvas-surface-natives-<system>` for it. `MpvGlClient` does the same on an OpenGL host of KiteCanvas of your own. (#171, #172, #173)
- On iOS, `MpvView` turns the video track off while the app is in the background, and on again after it. `decodeInBackground` keeps it on. (#175)
- `libmpv-kmp-compose` also builds for the desktop JVM, iOS and macOS. `MpvSurface(mpv, modifier, overlay)` and `rememberMpv { core -> }` work in common code. On Android, the `MpvSurface` overload with `vo`, `isOpaque` and `zOrder` now needs its `surfaceType`. (#174)
- `libmpv-kmp-native` and `libmpv-kmp` also build for Kotlin/Native on Linux (`linuxX64` and `linuxArm64`). The core trusts the CA file of the system there. (#162)
- `libmpv-kmp-native` and `libmpv-kmp` also build for tvOS, the tvOS simulator and the iOS simulator on Intel Macs (`tvosArm64`, `tvosSimulatorArm64`, `iosX64`). `MpvView` builds for them too. (#157, #158, #161)
- Each release also holds `LibmpvKmp.xcframework.zip`, the typed API for Swift. The Swift package in `swift` adds async sequences, results that throw, and the SwiftUI view `MpvVideo`. (#178, #179)
- On Apple platforms, `Flow.watch` gives the values of a flow to a callback until you close it. (#179)
- `libmpv-kmp-native` and `libmpv-kmp` also build for Kotlin/Native on Windows (`mingwX64`). A program there ships `libmpv-2.dll` beside it. (#163)
- Each release also holds mpv as one shared library with C headers, for macOS arm64, Linux x64 and arm64, and Windows x64, with a pkg-config file and a CMake package. (#159, #183)
- Each release also holds `Libmpv.xcframework.zip` for macOS, iOS, tvOS and their simulators, so a Swift app can use the C API of mpv. (#177)
- Outside Android, a new core starts with `vo=null`. Before, a file that started before its surface lost its video. (#174)
- The Windows build decodes with Direct3D 11 through `hwdec=d3d11va-copy`. (#154)
- The Android artifact no longer ships `libavdevice.so`, which held no devices. It has nine libraries per ABI. An app that names the libraries, for example in a packaging exclusion, drops that name. (#15)
- The native libraries of the desktop JVM have one artifact per system: `libmpv-kmp-macos-arm64-natives`, `libmpv-kmp-linux-x64-natives`, `libmpv-kmp-linux-arm64-natives` and `libmpv-kmp-windows-x64-natives`. A desktop app adds the ones it needs. Without one, the error at the first use names the artifact. (#164)
- `libmpv-kmp-view` also builds for the desktop JVM, macOS and iOS. `MpvView` is an AWT component on the JVM, and it holds an AppKit or a UIKit view on macOS and iOS. `MpvPixelClient` shows frames that mpv draws on the CPU on a KiteCanvas host of your own. The Android API does not change. (#170)
- Commands answer typed results. Every function of `MpvCommands` returns an `MpvTypedCommand`, and `Mpv.command` and `Mpv.commandAsync` return its type: `loadFile` answers the `Long` id of the playlist entry, `expandText` a `String`, `screenshotRaw` an `MpvRawImage`, and a command without a result `Unit`. An answer of another shape is a `Fail` that names the command, where `expandText` and `expandPath` used to answer an empty string. Code that read the raw node of a catalog command either uses the typed value, or declares the command as `MpvCommand` to get the node as before. `MpvView.playFile` answers the `Long` id and `MpvView.seek` answers `Unit`. (#87)
- `MpvCommands` gains the arguments it lacked: `arg` of `scriptBinding`, `comment` of `keybind`, `preserveOptions` of `playlistPlayIndex`, `albumArt` of `videoAdd`, and null bounds for `dumpCache`. A test now compares every argument with what mpv lists, not only the names. (#90)
- `MpvProperties.VideoRotate` reads `no` back as `VideoRotation.No`, where it answered `Degrees(0)`. (#90)
- `addStreamProtocol`, `MpvStreamProvider` and `MpvStream` work on macOS and iOS too, and live in common code. `MpvStream.read` takes an `MpvStreamBuffer`, which is `java.nio.ByteBuffer` on Android and the JVM, so existing providers do not change. (#126)
- The JVM artifact of `libmpv-kmp-native` carries the reachability metadata that GraalVM needs for its JNI classes. No native image was built with it yet. (#166)
- KiteCanvas moves to 0.4.0 in every module. `MpvRenderer.currentFrame()` is removed. Use the new `rememberMpvPainter(renderer)`, a painter that draws the newest frame and draws again for each new one, or `MpvCanvas`. When Android takes the OpenGL ES context away, the renderer now stops and sets `MpvRendererStats.failure`, instead of showing nothing with no reason. When no context can start at all, the renderer falls back to the pixel path at once, not after 5 seconds. In a window with no frame metrics, such as a `Popup`, `MpvCanvas` copies each frame instead of showing one that stops changing.
- `MpvSurface` hosts its surface in KiteCanvas's `KiteSurface` composable (`kitecanvas-surface-compose`), the same `KiteSurfaceView` that `MpvView` uses. Its parameters do not change. `libmpv-kmp-compose` now needs minSdk 24, up from 21, and androidx Compose 1.13.0, up from 1.9.0, because KiteCanvas is built on Compose Multiplatform 1.13.0. `components-resources` is not part of it. (yuroyami/KiteCanvas#35)
- `libmpv-kmp` depends on kotlinx.coroutines 1.12.0-rc01, up from 1.11.0.
- A hook handler that throws no longer holds mpv while its stack trace is logged. The core continues mpv first, then logs the failure. On Kotlin/Native the trace can take seconds to format. (#197)
- `checkAndroidNatives` refuses a library built for another architecture than its ABI folder, and a JNI library that does not export a function for every `external fun` of `MpvNative`, `MpvAndroidNative` and `MpvRenderNative`. It reads the dynamic symbol table, where it used to search the file for one name. (#99)
- `buildscripts/include/depinfo.sh` pins the commit of each upstream tag and the SHA-256 of each tarball (Lua, libunibreak, llvm-mingw). `download-deps.sh` stops when a source does not match, so a moved tag or a replaced tarball cannot reach a release. (#56)
- On API 30 and later, `MpvView` and `MpvSurface` ask Android for a display rate that suits the frame rate of the file (`Surface.setFrameRate` with `container-fps`), so a 24 fps film can play on a multiple of 24 where the panel has one. Only seamless switches are allowed, and the request is cleared when the surface goes. (#63)
- A render that fails on the Android GPU path of `MpvCanvas` now stops the renderer the way `close()` does: it hands back each new frame, then sets `vo=null` before the render context goes, so the core keeps its video track for the next renderer. `requestSize` documents that a width or a height of 0 or less keeps the current size. (#92, #93)
- `rememberMpvStartup` is new: it starts the core on a background thread and answers `MpvStartup.Starting`, then `Ready` or `Failed`, so the UI does not wait for `mpv_initialize`. `MpvPlayer` now also starts its core on a background thread and calls `onReady` once the core is attached. `rememberMpvRenderer` closes its renderer when Compose abandons the composition, where it used to stay attached to the core. (#91)
- `MpvSurface` makes a new surface when its `vo` changes, so the core attaches it with the new output. Before, the first `vo` stayed. The new overload `MpvSurface(mpv, options)` takes `vo` and `surfaceType` from the `MpvOptions` that started the core. (#94)
- `MpvOptions.applyTo` throws an `MpvException` that names the first option mpv refuses, where it used to drop the failure. The new `MpvOptions.start` applies the options, initialises the core, and then applies a `profile` that only `mpv.conf` in `configDir` defines: mpv reads that file during `initialize`, so such a profile was unknown before and silently missing. `MpvView` and `rememberMpv` use `start`. The `MpvOptions` KDoc now states the order: fields and `extra`, then `mpv.conf`, then a profile of `mpv.conf`. (#83)
- `Mpv.observe` no longer turns a value that its codec rejects into null. The flow ends with an `MpvException` of `MpvError.PROPERTY_FORMAT` that names the property, and any other exception of a custom codec reaches the collector. Null now means only that mpv reports the property unavailable. A read that fails to decode also names the property in `Fail.detail`. (#84)
- A core that stops answering no longer freezes the app through its surface. `MpvSurfaceClient`, which `MpvView` and `MpvSurface` use, makes its mpv calls on a thread of its own. When a surface goes, it waits at most 2 seconds for mpv to let go, then logs a warning and returns. (#196)
- `MpvCanvas` stops rendering while it is off screen. The renderer takes each new frame from mpv without drawing it, and draws the current frame again when the canvas comes back. `MpvRendererStats.framesSkipped` counts the skipped frames. (#131)
- The pixel path of `MpvCanvas` (the desktop JVM, macOS, iOS, and the Android fallback) renders each frame straight into the frame buffer of its `LiveImage`, which saves one frame of memory per renderer. When the video size changes, the memory of the old size goes with the next draw instead of waiting for the garbage collector. (#192, #193)
- On Android, `MpvCanvas` renders into the buffers of a KiteCanvas `GpuImage` (`kitecanvas-surface-compose` 0.2.2), which owns the EGL context, the buffers and the GL thread. `libmpv_kmp_render.so` now holds only mpv's render calls. The public API does not change. API 29 and 30 now copy each frame into CPU memory, as API 26 to 28 did: from API 31 a buffer is reused only after the window's frame metrics prove that the UI renderer has finished reading it. (yuroyami/KiteCanvas#90)
- `MpvView` hosts its surface in a KiteCanvas `KiteSurfaceView` (`kitecanvas-surface` 0.2.0, Kotlin only). Its `SurfaceView` now asks for 8-bit colour (RGBX 8888), where the platform default is 16-bit. The opt-in `SurfaceHandshake` is replaced by `MpvSurfaceClient`, which `MpvView` and `MpvSurface` share. (yuroyami/KiteCanvas#35)
- The library is renamed to libmpv-kotlin-multiplatform. Update the dependency lines, the imports, and any list of library files:

  | Before | After |
  |---|---|
  | repository `yuroyami/libmpvKt` | `yuroyami/libmpv-kotlin-multiplatform` |
  | package `io.github.yuroyami.libmpvkt` | `io.github.yuroyami.libmpv` |
  | artifacts `libmpvkt`, `libmpvkt-native`, `libmpvkt-view`, `libmpvkt-compose`, `libmpvkt-canvas` | `libmpv-kmp`, `libmpv-kmp-native`, `libmpv-kmp-view`, `libmpv-kmp-compose`, `libmpv-kmp-canvas` |
  | `libmpvkt_jni.so`, `libmpvkt_render.so` | `libmpv_kmp_jni.so`, `libmpv_kmp_render.so` |
  | `InternalLibmpvKtApi`, `BuildInfo.LIBMPVKT` | `InternalLibmpvKmpApi`, `BuildInfo.LIBMPV_KMP` |
  | logcat tag `libmpvKt` | `libmpv-kmp` |

  The group stays `io.github.yuroyami`. The other eight native libraries keep their names.
- Releases move to Maven Central. Add `mavenCentral()` and drop the `https://yuroyami.github.io/maven` repository. Versions 0.3.0 and older stay in that repository, under the old names.
- Two new artifacts come in by themselves: `libmpv-kmp-android-natives` holds the ten native libraries of `libmpv-kmp-native`, and `libmpv-kmp-canvas-android-natives` holds `libmpv_kmp_render.so`. They are plain jars with the libraries under `lib/<abi>/` and the keep rules under `META-INF/proguard/`.
- The AARs keep their classes in `libs/<artifact>-jvm.jar` and have no `aar-metadata.properties`. Gradle therefore no longer checks that the app's compile SDK is 35 or newer. The floor still applies, so check it yourself.
- The project builds with the Kotlin toolchain (the `./kotlin` script) instead of Gradle, on Kotlin 2.5.0. The macOS and iOS klibs need Kotlin 2.5.0 or newer in the app. The JVM and Android artifacts still load in an app on Kotlin 2.4. The device tests run in a separate Gradle build under `verification/`.
- Each module commits a dump of its Android API under `api/android/`, and a check fails when the public API changes without a new dump.
- `MpvNative.initAndroid`, `MpvNative.surfaceHandle` and `MpvNative.releaseSurfaceHandle` move to the new object `MpvAndroidNative` in the same package. `MpvNative` keeps every other function, and `libmpv-kmp-native` now also builds for the desktop JVM.
- `Mpv` moves to common code, and `libmpv-kmp` now also builds for the desktop JVM. `Mpv.create()` is new and takes no context. On Android, create the first core with `Mpv.create(context)`; until then, `Mpv.create()` throws an `IllegalStateException` that says so.
- These members of `Mpv` become extensions in the same package. Kotlin code in that package compiles as before. Code in another package adds one import per name, for example `import io.github.yuroyami.libmpv.create`:
  - `Mpv.create(context)`, `attachSurface`, `detachSurface` and `attachedSurface` (Android only).
  - `addStreamProtocol` (Android and the JVM).
- `screenshot` and `thumbnail` stay Android extensions, but their JVM class changes from `MpvExtrasKt` to `MpvBitmapsKt`. Java callers update the class name.
- `Mpv.screenshotPixels` is new on every platform. It returns the current frame as a KiteCanvas `PixelBuffer` that wraps mpv's bytes with no copy, and `bgr0` frames come back opaque. `libmpv-kmp` brings `kitecanvas-pixels` 0.1.0 for it. `screenshot` now also exists on the desktop JVM (a `BufferedImage`) and on macOS and iOS (a `CGImage` that the caller releases). On Android it keeps its signature, and KiteCanvas copies the frame into the `Bitmap`.
- `libmpv-kmp-native` and `libmpv-kmp` now also build for `macosArm64`, `iosArm64` and `iosSimulatorArm64`. On the desktop JVM, the JNI library `mpv_kmp_jni` ships inside the `libmpv-kmp-native` jar for macOS arm64, Linux x64 and arm64, and Windows x64. They show video through `MpvView` and `MpvCanvas`.
- Stream providers (`addStreamProtocol`, `MpvStreamProvider`, `MpvStream`) work on the desktop JVM.
- A desktop app that shrinks its build with ProGuard keeps `MpvNative` and the stream types itself. `docs/getting-started.md` has the rules. The Android artifacts bring the same rules by themselves.
- `sample-desktop` plays a file in a window, or with `--console` prints each change of the playback state. `sample-ios` is new. Both show the Compose screen of `sample-shared`, which the Android sample shows too. (#185)
- The JVM jar and the Apple klibs carry mpv, linked from static mpv trees that CI builds for `macos-arm64`, `ios-arm64`, `ios-simulator-arm64`, `ios-simulator-x64`, `tvos-arm64`, `tvos-simulator-arm64`, `linux-x64`, `linux-arm64` and `windows-x64`. Each release attaches the nine trees as `libmpv-kmp-tree-<platform>.tar.gz`.
- The trees are LGPL builds: mpv with `-Dgpl=false`, and FFmpeg without `--enable-gpl`. The desktop and Apple libraries are therefore LGPL-3.0-or-later. The POM names the licence. `docs/licensing.md` explains what each means for an app.
- The Linux libraries play audio through a static alsa-lib 1.2.16.1, which reads the system's ALSA configuration and plugins. `BuildInfo.ALSA_LIB` names its version.
- The Windows library is built with llvm-mingw and links a zlib 1.4 of its own. `BuildInfo.ZLIB` names its version. The DLL needs only Windows system DLLs and the Universal C Runtime.
- The iOS trees have no Lua, so the Lua properties and the scripts are missing there.
- Every new core checks https certificates. `Mpv.create()` sets `tls-verify=yes` and `tls-ca-file` to a PEM file of the certificate authorities the platform trusts: the app's network security config on Android, the JVM's trust store on the desktop, and Mozilla's list (from curl, MPL-2.0) on macOS and iOS. A stream whose certificate fails now ends with an error instead of playing. Set `tls-verify=no` before `initialize`, or `MpvOptions(tlsVerify = false)`, to accept any server. `MpvOptions.tlsCaFile` now only names the file, and no longer turns the check on. (#19)
- Subtitles use the system fonts with nothing from the app: libass reads them through fontconfig on Android and Linux, CoreText on macOS and iOS, and DirectWrite on Windows. On Android, `Mpv.create(context)` writes a `fonts.conf` for `/system/fonts` and sets `FONTCONFIG_FILE`, unless the app set it first. `MpvOptions.subFontProvider` now defaults to `Auto`, and `subfont.ttf` is no longer needed. (#7)
- FFmpeg has the DASH demuxer, through libxml2 2.15.4. fontconfig 2.18.4 is in the Android and Linux builds. `BuildInfo.LIBXML2` and `BuildInfo.FONTCONFIG` name both versions.
- The native libraries move to mpv 0.42.0, FFmpeg 9.1, libplacebo 7.387.0, dav1d 1.5.5, Mbed TLS 3.6.8, HarfBuzz 15.2.0, FreeType 2.15.0, FriBidi 1.0.18 and libunibreak 8.0.1. The Android libraries are built with NDK r30. Mbed TLS 3.6.8 fixes three security issues in TLS 1.3 and in TLS 1.2 session resumption (CVE-2026-93843, CVE-2026-115491, CVE-2026-93831). `BuildInfo` names each version. (#146)
- The sample no longer ships `cacert.pem`.
- `MpvNative.create` sets the C numeric locale before every `mpv_create`, not only once at `initAndroid`. mpv returns no core under any other numeric locale, and an app can change the locale at any time.
- `MpvRenderContext` is new on every platform. It binds mpv's render API (`mpv/render.h`) with the software renderer and draws each frame into a KiteCanvas `PixelBuffer` that the app owns. The frame format follows the buffer layout, and the result is marked opaque. Creating the context sets `vo=libmpv`, and closing it sets `vo=null` before the context is freed, so the core keeps its video track. On the JVM and Android, mpv renders into memory of the context, and the frame is then copied into the array, so no array stays pinned while mpv renders. `MpvNative` has the matching low-level `render*` functions. (#150)
- `libmpv-kmp-canvas` now also builds for the desktop JVM, macOS and iOS. There, `MpvRenderer` draws pixel frames of `MpvRenderContext` into a KiteCanvas `LiveImage`, at the size of the video, and `MpvCanvas` scales the frame to fit with black bars. `libmpv-kmp-canvas` brings `kitecanvas-pixels-compose` 0.1.0 on those platforms. On Android the GPU path and its API stay as they were. When the GPU path cannot start, because EGL or the hardware buffers fail, the Android renderer draws pixel frames instead, and `MpvRendererStats.readback` is true. `MpvRendererStats` and `MpvRendererException` move to common code with the same names. (#151)
- `libmpv-kmp-canvas` now uses JetBrains Compose Multiplatform 1.13.0 instead of androidx Compose 1.9.0. On Android this brings androidx Compose 1.13.0 into the app. `components-resources` is not part of it.
- The surface on Android belongs to the core, and every handle of that core shares it. Closing a client no longer releases a surface that the core still uses, and the core releases it when it ends. Attach and detach calls on one core run one at a time, so overlapping calls lose no reference and release none twice. (#78)
- `Mpv.initialize()` runs once per core, also when two threads call it at the same time. The second call throws `IllegalStateException` instead of calling `mpv_initialize` again, which trips an assertion in mpv and ends the process. After a failed `initialize()` the core cannot start again: close it and create a new one. (#79)
- An interrupt no longer stops `Mpv.close()` halfway on the JVM and Android. Before, an interrupt during the wait for the event thread threw `InterruptedException`, left the core alive and made every later `close()` do nothing. Now the close finishes, and the thread's interrupt flag is set again when it returns. The same holds for the `MpvRenderer` of `libmpv-kmp-canvas`: its close waits for its render thread through an interrupt, so the render context still ends before the core. (#80)
- The flows of `Mpv.observe()` and `Mpv.observeNode()` now complete when their handle closes or the core shuts down, for example after a `quit`. Before, a collector stayed suspended until the app cancelled it. (#81)
- A stream provider registered through a client of a core now belongs to that core. It keeps serving the core after the client closes, and the core releases it when it ends. Before, such a provider was never released. The core also frees the native record of every stream it opened when it ends; before, each opened stream left one behind. (#82)
- Three implementation types leave the public API. Code that used them moves as follows:
  - `NodeCodec`, `NodeCodec.ResultEnvelope` and `NodeCodec.EventEnvelope` are now internal. They were the byte format of the JNI calls. Use `MpvNode` and the typed calls of `Mpv` instead.
  - `MpvCommands.all` is now internal. It was a test table with dummy arguments. Read mpv's own list through `mpv[MpvProperties.CommandList]`.
  - `MpvOptions.OptionSink` and `MpvOptions.applyTo(OptionSink)` are now internal. They recorded options for a host test. Pass the options to a core instead.

  `docs/typed-api.md` now lists the supported API. (#88)
- The class of each catalog key now says what it can do, and `Mpv` takes the matching interface: `get`, `getAsync` and `observe` take an `MpvReadable`, `set` and `setAsync` an `MpvWritable`, and `setOption` an `MpvOption`. A wrong call no longer compiles, where before it threw `UnsupportedOperationException` or reached mpv:
  - 115 keys that mpv only reports, such as `TrackList`, `Duration` and `VideoParams`, are now `MpvReadOnlyProperty`.
  - 12 keys that a running core takes but that are no options, such as `TimePos`, `PlaylistPos` and `StreamOpenFilename`, are now `MpvRuntimeProperty`. Set them with `set` after `initialize`.
  - `Profile` is now `MpvWriteOnlyProperty`.
  - `MpvProperties.optionInfo` returns an `MpvReadOnlyProperty`, `MpvProperties.option` an `MpvRuntimeProperty`, and `MpvProperties.all` a list of `MpvKey`.
  - The codecs of the read-only values (`MpvTrack.Codec`, `AudioParams.Codec` and the others) are now `MpvDecoder` and have no `encode`.

  Calls on catalog keys compile as before. Code that stores a key in a variable of type `MpvProperty<T>` uses the new class or `MpvReadable<T>`. `MpvCodecs` holds the codecs of mpv's plain types, for keys an app declares itself. (#85)
- A failed write now names what it was for: `set`, `setAsync`, `setNode`, `setString`, `delete` and the typed `setOption` put the property or option name in `MpvResult.Fail.detail`, and `setOption(name, value)` puts `name=value` there. Before, the detail was null. mpv runs `delete` as its `del` command, so an unknown name there fails with `MpvError.COMMAND`. The assignment `mpv[key] = value` still drops the result; `docs/typed-api.md` shows the checked form. (#86)

## [0.3.0] - 2026-09-26

- `MpvView.prepare` starts a core without touching the view, so it can run off the main thread, and `MpvView.attach` then gives that core to the view on the main thread. `mpv_initialize` loads the configuration and starts the core's threads, which on a slow device froze the picture and every key. `initialize` stays, as `attach(prepare(...))`. (#76)
- Every release attaches a `libmpvkt-symbols-<abi>.zip` beside each natives zip: the unstripped copies of the same libraries, for a crash reporter or `ndk-stack`. The NDK keeps the unstripped `libc++_shared.so` itself, so the zip leaves it out. (#10)
- FFmpeg and mpv now link with a build id, so a crash in them can be matched to its symbol file. The packaging refuses a library whose packaged and unstripped copies differ in build id.
- The native versions are the same as in 0.2.0.

## [0.2.0] - 2026-09-17

The typed Kotlin API. `MPVLib` still works, so a 0.1.0 app moves by bumping the version.

- `Mpv`: one class per mpv core, as many cores per process as you make. Properties through `mpv[key]`, commands through `command`, events and logs as flows, hooks, and `close` that ends the event thread with the core.
- The catalogs: 399 properties and 71 commands with the type mpv gives each one, 55 enums for the options that take a fixed set of strings, and typed values for tracks, chapters, the playlist, audio and video parameters, the demuxer cache and the rest. A device test checks every name against mpv's own `property-list` and `command-list`.
- `playback`: the twelve properties a player screen watches, reduced to one state with a status of Idle, Loading, Playing, Paused, Buffering or Ended.
- Stream providers: an app can answer for a URI scheme itself, so a `content://` file plays through `ContentResolverStreamProvider` without a path mpv can open.
- The module split: `libmpvkt-native` holds the libraries and the raw binding, `libmpvkt` the API. An app still names `io.github.yuroyami:libmpvkt` and gets both.
- `MPVLib` is deprecated and calls `Mpv` underneath. It still behaves as in 0.1.0: callbacks on the core's event thread in mpv's order, `getPropertyInt` truncating a double, `terminal-default` logs, and the `eventProperty`, `event` and `logMessage` entry points.
- Every core starts with `vo=null`. Attaching a surface, or creating an `MpvRenderer`, sets the real output, so a file started before its surface keeps its video.
- An app needs compile SDK 35 or newer and Kotlin targeting JVM 11 or newer. The build itself uses SDK 37 and JDK 21.
- Fixed since 0.1.0: text crosses the JNI boundary as standard UTF-8, so a string from mpv that is not valid UTF-8 no longer aborts a debuggable app. 0.1.0's docs said every https URL fails without a CA bundle; mpv in fact checks no certificate unless `tls-verify=yes`, and the docs now say so.
- `libmpvkt-view`: `MpvView`, an Android View that carries mpv's output, with `SurfaceType` documenting the SurfaceView or TextureView choice where you make it, and `MpvOptions`, the startup options with a type each.
- `libmpvkt-compose`: `MpvSurface`, mpv in Compose with no View in between, and `MpvPlayer` for apps that want the view inside a composition. Compose is a floor, not a pin: Gradle raises it to whatever the app uses.
- `libmpvkt-canvas`, experimental: `MpvCanvas` draws mpv through mpv's own render API into a ring of hardware buffers, so the video is an ordinary Compose image that can be rotated, blurred or captured. Zero copies from API 29; a readback below it. Both paths are proven on Android 15 and Android 9; `gpu-next` does not drive the render API and the docs say so. The speed measurement that would end the experimental label needs a phone and has not run.
- The JNI symbols moved with the binding: they are `Java_io_github_yuroyami_libmpvkt_jni_MpvNative_*` now. Only an app that looked the old ones up by hand would notice.
- The native versions are the same as in 0.1.0: mpv 0.41.0, FFmpeg 9.0.1, libass 0.17.5, libplacebo 7.360.1, dav1d 1.5.4, Mbed TLS 3.6.7, HarfBuzz 14.4.0, FreeType 2.14.3, FriBidi 1.0.16, libunibreak 7.0 and Lua 5.2.4, compiled with NDK 29.0.14206865.

## [0.1.0] - 2026-09-06

First release, served from `https://yuroyami.github.io/maven`.

```kotlin
implementation("io.github.yuroyami:libmpvkt:0.1.0")
```

- `MPVLib`, the mpv-android JNI surface, under `io.github.yuroyami.libmpvkt`: one core per process, options, properties, commands, observers, log observers, thumbnails.
- `BuildInfo`, the versions inside, readable before the core exists.
- mpv 0.41.0, FFmpeg 9.0.1 built with `--enable-gpl --enable-version3`, libass 0.17.5, libplacebo 7.360.1, dav1d 1.5.4, Mbed TLS 3.6.7, HarfBuzz 14.4.0, FreeType 2.14.3, FriBidi 1.0.16, libunibreak 7.0, Lua 5.2.4. Compiled with NDK 29.0.14206865 for API 21.
- Four ABIs in one AAR, every library aligned to 16 KB pages, `libc++_shared.so` included.
- Consumer keep rules, so a shrunk build needs no ProGuard lines of its own.
