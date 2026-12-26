# The typed API

`Mpv` is the class an app uses. Every property, command and event has a Kotlin type, errors come back as values, and events arrive as flows. The older `MPVLib` still works and is deprecated.

## Creating and closing

One `Mpv` is one mpv core. Several can exist in one process.

```kotlin
val mpv = Mpv.create(context)
mpv.setOption(MpvProperties.Vo, VideoOutput.Null)  // opens with no window; attachSurface sets gpu
mpv.setOption("gpu-context", "android")
mpv.setOption("opengl-es", "yes")
mpv.setOption(MpvProperties.Hwdec, HwdecMode.Auto)
mpv.initialize().getOrThrow()
// ... play something ...
mpv.close()
```

`Mpv` is `AutoCloseable`, so `use { }` closes it on the way out. Options are read at `initialize`; after that the same keys work as properties.

`Mpv.create(context)` is Android only. It is an extension, so code outside the package `io.github.yuroyami.libmpv` imports it: `import io.github.yuroyami.libmpv.create`. The same goes for `attachSurface`, `detachSurface`, `attachedSurface`, `screenshot` and `thumbnail`.

`mpv.screenshotPixels()` returns the current frame as a KiteCanvas `PixelBuffer` on every platform, with no copy. `screenshot()` turns it into the image type of the platform: a `Bitmap` on Android, a `BufferedImage` on the desktop JVM, and a `CGImage` on macOS and iOS, which the caller releases with `CGImageRelease`.

`Mpv.create()` takes no context and works on every platform. On Android it works once `Mpv.create(context)` has run in the process. On the desktop JVM, macOS and iOS, the core starts with `vo=null`, and `MpvView`, `MpvSurface` and `MpvCanvas` set the video output they need.

## Reading and writing properties

```kotlin
mpv[MpvProperties.Pause] = true
val duration: Double? = mpv[MpvProperties.Duration].getOrNull()
val tracks: List<MpvTrack> = mpv[MpvProperties.TrackList].getOrNull().orEmpty()
```

Reading through the index operator returns an `MpvResult`: `getOrNull()` for the value, `getOrThrow()` to fail loudly, or a `when` over `Ok` and `Fail` when the error matters.

An assignment cannot return a value, so `mpv[MpvProperties.Pause] = true` drops the result of the write. Use it only where a failure does not matter. Where it does, call `set`, which is the same write and returns the result:

```kotlin
mpv.set(MpvProperties.Volume, 150.0).getOrThrow()
mpv.set(MpvProperties.Volume, 150.0).onFail { fail ->
    // fail.detail is "volume", the property the write was for.
    mpv.set(MpvProperties.Volume, 100.0)
}
```

Every failed write and every failed `setOption` names its property or option in `Fail.detail`. A property mpv has no value for (no file loaded, for example) is a `Fail` with `MpvError.PROPERTY_UNAVAILABLE`.

The class of a key says what it can do, so the compiler rejects a call that mpv would refuse:

| Key class | Example | `get` and `observe` | `set` | `setOption` |
|---|---|---|---|---|
| `MpvProperty` | `Pause`, `Volume` | yes | yes | yes |
| `MpvRuntimeProperty` | `TimePos`, `PlaylistPos` | yes | yes | no |
| `MpvReadOnlyProperty` | `TrackList`, `Duration` | yes | no | no |
| `MpvWriteOnlyProperty` | `Profile` | no | yes | yes |

A key of your own takes a codec from `MpvCodecs`, for example `MpvReadOnlyProperty("vo-passes", MpvCodecs.Node)`. The raw calls (`getNode`, `setNode`, `setString`, `setOption(name, value)`) take any name, and mpv answers with a `Fail` when it refuses.

## Watching a property change

```kotlin
lifecycleScope.launch {
    mpv.observe(MpvProperties.TimePos).collect { seconds ->
        if (seconds != null) updateSeekBar(seconds)
    }
}
```

The flow starts with the current value and is conflated: a slow collector sees the newest value, never a backlog. It emits null while mpv reports the property unavailable, and only then. A value that the property's codec rejects ends the flow with an `MpvException` of `MpvError.PROPERTY_FORMAT` that names the property, the same error that a read returns. Use `observeNode` for the raw values.

## Commands

```kotlin
mpv.command(MpvCommands.loadFile(url))
mpv.command(MpvCommands.seek(10.0))
mpv.command(MpvCommands.seek(90.0, SeekMode.Absolute, SeekPrecision.Exact))

// A command that takes a while, without blocking the caller:
val result = mpv.commandAsync(MpvCommands.screenshotRaw())
```

The type of a command says what mpv answers, and `command` and `commandAsync` return that type:

| Command | Result |
|---|---|
| `loadFile` | `Long`, the id of the playlist entry, the one `StartFile` and `EndFile` carry |
| `loadList` | `MpvLoadedList` |
| `loadScript` | `Long`, the client id of the script |
| `expandText`, `expandPath`, `escapeAss` | `String` |
| `screenshot` | `String?`, the path of the file |
| `screenshotRaw` | `MpvRawImage` |
| `osdOverlay` | `MpvOverlayBounds?`, the box of the text when `computeBounds` is on |
| every other command | `Unit` |

An answer of another shape is a `Fail` with `MpvError.PROPERTY_FORMAT`, and its `detail` names the command.

`MpvCommands` holds 71 commands. It covers every argument mpv gives them, except the `legacy` ones that mpv keeps for old scripts. Some choices of a flag are not named either, such as `osd` for a screenshot. Everything else goes through the raw call, which answers an `MpvNode`:

```kotlin
mpv.command(MpvCommand.of("some-command", "arg"))
mpv.command(MpvCommand.named("some-command", "name" to "arg"))
// With a decoder, a command of your own is typed too:
val path: MpvResult<String> = mpv.command(MpvTypedCommand(MpvCommand.of("normalize-path", "a/../b"), MpvCodecs.Str))
```

## Events

```kotlin
lifecycleScope.launch {
    mpv.events.filterIsInstance<MpvEvent.EndFile>().collect { end ->
        if (end.reason == EndFileReason.Error) showError(end.fileError)
    }
}
```

`events` has no replay. Subscribe before the command that produces the event, or the event is gone.

## Playback state

Twelve properties reduced to one value, which is usually what a player screen wants:

```kotlin
mpv.playback.collect { state ->
    when (state.status) {
        MpvPlaybackState.Status.Buffering -> showSpinner(state.bufferingPercent)
        MpvPlaybackState.Status.Playing -> showControls(state.positionSeconds, state.durationSeconds)
        else -> Unit
    }
}
```

## Logs

```kotlin
mpv.requestLogMessages(MpvLogLevel.Info)
lifecycleScope.launch { mpv.logs.collect { Log.i("mpv", "${it.prefix}: ${it.text}") } }
```

## Hooks

A hook pauses mpv at a point in its own work until the handler returns, which is how a file's URL is rewritten before it opens:

```kotlin
mpv.hook("on_load") {
    val url = mpv[MpvProperties.StreamOpenFilename].getOrNull()
    if (url != null && url.startsWith("myscheme://")) {
        mpv[MpvProperties.StreamOpenFilename] = resolve(url)
    }
}
```

## Feeding mpv your own bytes

A stream provider answers for one URI scheme, so a file the app can open but mpv cannot gets played anyway:

```kotlin
mpv.addStreamProtocol("content", ContentResolverStreamProvider(context))
mpv.command(MpvCommands.loadFile("content://media/external/video/media/42"))
```

`ContentResolverStreamProvider` ships with the library and is Android only. Any other source is an `MpvStreamProvider` of your own: `open` returns an `MpvStream` with `read`, `seek`, `size` and `close`.

`addStreamProtocol` works on every platform. `read` gets an `MpvStreamBuffer`, which is `java.nio.ByteBuffer` on Android and the JVM. Common code fills it with `put(bytes, offset, length)`. The function is an extension: import `io.github.yuroyami.libmpv.addStreamProtocol`.

## The window

The window functions are Android only.

```kotlin
override fun surfaceCreated(holder: SurfaceHolder) {
    mpv.attachSurface(holder.surface, VideoOutput.Gpu.value)
}

override fun surfaceDestroyed(holder: SurfaceHolder) {
    mpv.detachSurface()
}
```

`attachSurface` sets `wid`, `force-window` and `vo` together; `detachSurface` puts `vo` back to `null` before the surface dies. Tell mpv about a size change through `mpv[MpvProperties.AndroidSurfaceSize] = "${w}x$h"`.

## Errors

```kotlin
when (val r = mpv[MpvProperties.Duration]) {
    is MpvResult.Ok -> use(r.value)
    is MpvResult.Fail -> if (r.error == MpvError.PROPERTY_UNAVAILABLE) waitForFile() else report(r)
}
```

`MpvError` is the `mpv_error` table as an enum. `getOrThrow()` throws `MpvException` carrying the same error.

## The supported API

- `Mpv` and its extensions, the catalogs `MpvProperties` and `MpvCommands`, `MpvNode`, `MpvCodec`, `MpvResult`, `MpvEvent` and `MpvRenderContext` are the supported API.
- `Mpv.onBeforeClose` is supported. A renderer or another helper registers there to finish its work before the core ends.
- `MpvNative` and `MpvAndroidNative` in `libmpv-kmp-native` are the raw binding. They need `@OptIn(MpvNativeApi::class)`, and any release can change them.
- A declaration marked `@InternalLibmpvKmpApi` is for the modules of this library only. An app that opts in to it gets no support.

## Coming from MPVLib

`MPVLib` still compiles and still works; it now calls `Mpv` underneath. The moves are one line each:

| MPVLib | Mpv |
|---|---|
| `MPVLib.create(context)` | `val mpv = Mpv.create(context)` |
| `MPVLib.init()` | `mpv.initialize().getOrThrow()` |
| `MPVLib.destroy()` | `mpv.close()` |
| `MPVLib.setOptionString("vo", "gpu")` | `mpv.setOption(MpvProperties.Vo, VideoOutput.Gpu)` |
| `MPVLib.setPropertyBoolean("pause", true)` | `mpv[MpvProperties.Pause] = true` |
| `MPVLib.getPropertyDouble("duration")` | `mpv[MpvProperties.Duration].getOrNull()` |
| `MPVLib.command(arrayOf("loadfile", url))` | `mpv.command(MpvCommands.loadFile(url))` |
| `MPVLib.observeProperty("time-pos", MPV_FORMAT_DOUBLE)` plus an observer | `mpv.observe(MpvProperties.TimePos).collect { }` |
| `MPVLib.addLogObserver { }` | `mpv.logs.collect { }` |
| `MPVLib.attachSurface(surface)` | `mpv.attachSurface(surface)` |

The one difference that is not a rename: `MPVLib` allows one core per process, `Mpv` allows as many as you make.
