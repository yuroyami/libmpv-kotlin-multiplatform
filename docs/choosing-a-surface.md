# Choosing a surface

There are three ways to show the video. Which ones exist, and what each one costs, depends on the platform.

- `MpvView` is a native view: an Android View, a UIKit view, an AppKit view or an AWT component.
- `MpvSurface` hosts a native surface in Compose, on Android, iOS and the desktop JVM.
- `MpvCanvas` draws the video as a plain Compose image. It is experimental.

In the tables, "with a copy" means that the hardware decodes and each frame is then copied into system memory.

## Android

Pick `MpvView` in a View app and `MpvSurface` in a Compose app.

| | Hardware decoding | HDR | In Compose | Source |
|---|---|---|---|---|
| `MpvView`, `MpvSurface` | With no copy or with a copy | mpv tone-maps to SDR | Draw over it. Clip and fade only with `SurfaceType.Texture` | Device tests. HDR is not tested |
| `MpvCanvas` | With a copy | mpv tone-maps to SDR | Clip it, fade it, draw over it, blur it | Device tests, run on an Android 15 phone. HDR is not tested |

## iOS

Pick `MpvView` in a UIKit or SwiftUI app and `MpvSurface` in a Compose app. Pick `MpvCanvas` to transform the video in Compose.

| | Hardware decoding | HDR | In Compose | Source |
|---|---|---|---|---|
| `MpvView` | With a copy (`videotoolbox-copy`) | SDR only | Not a composable | `MpvViewIosTest` on the simulator. Not tested on a device |
| `MpvSurface` | With a copy (`videotoolbox-copy`) | SDR only | Draw over it | `MpvSurfaceIosTest` on the simulator. Not tested on a device |
| `MpvCanvas` | With a copy (`videotoolbox-copy`) | SDR only | Clip it, fade it, draw over it, blur it | Core tests on the simulator. Not tested on a device |

## macOS, in a native app

Pick `MpvView` in an AppKit app and `MpvCanvas` in a Compose app. Compose cannot host a native view here, so `MpvSurface` keeps its size and shows no video.

| | Hardware decoding | HDR | In Compose | Source |
|---|---|---|---|---|
| `MpvView` | With a copy (`videotoolbox-copy`) | SDR only | Not a composable | `MpvViewMacosTest`, `VideoToolboxTest` |
| `MpvCanvas` | With a copy (`videotoolbox-copy`) | SDR only | Clip it, fade it, draw over it, blur it | `PixelRendererTest`, `VideoToolboxTest` |

## The desktop JVM

Pick `MpvView` in a Swing or AWT app and `MpvSurface` in a Compose app. Pick `MpvCanvas` to transform the video in Compose.

| | Hardware decoding | HDR | In Compose | Source |
|---|---|---|---|---|
| `MpvView` | macOS and Windows: with a copy. Linux: none | SDR only | Not a composable. It covers the Swing components that overlap it | `MpvViewJvmTest` |
| `MpvSurface` | As `MpvView` | SDR only | Only its `overlay` can draw over it | `MpvSurfaceJvmTest` |
| `MpvCanvas` | macOS and Windows: with a copy. Linux: none | SDR only | Clip it, fade it, draw over it, blur it | `PixelRendererTest`, `MpvCanvasSceneTest` |

Outside Android, `MpvCanvas` draws each frame on the CPU at the size of the video. [The Compose canvas](compose-canvas.md#the-pixel-path) has the measured cost. `MpvView` draws with the GPU where it can: [How MpvView draws](#how-mpvview-draws-outside-android).

## MpvView outside Android

`MpvView` takes a core that is already initialised, and it does not own the core. Create it and use it on the main thread, which is the event thread in AWT.

```kotlin
val mpv = Mpv.create()
mpv.initialize().getOrThrow()

frame.add(MpvView(mpv))                  // AWT and Swing: the view is the component
parent.addSubview(MpvView(mpv).view)     // UIKit and AppKit: add its `view`

mpv.command(MpvCommands.loadFile(path))
```

Call `close()` on the view, then on the core. The view skips the frames while it is not in a window, and the picture comes back with it. `stats` counts the frames and says why the renderer stopped, if it did.

### How MpvView draws outside Android

`MpvView` starts with OpenGL and changes to pixel frames by itself when OpenGL does not start. `stats.renderer` names the active one, and `stats.fallbackReason` says why it changed. Pass `renderer = MpvViewRenderer.Pixels` to start with pixel frames.

| | OpenGL | Pixel frames |
|---|---|---|
| Who draws | The GPU, at the size of the view | One CPU thread, at the size of the video |
| macOS and iOS | Yes. iOS uses OpenGL ES | Fallback |
| JVM on macOS, and on Linux with X11 | Yes, with the artifact `io.github.yuroyami:kitecanvas-surface-natives-<system>` in the version of KiteCanvas that this library uses | Fallback |
| JVM on Windows, and on Linux with Wayland only | No | Always |

The systems of that artifact have the same names as those of the natives artifacts, for example `macos-arm64`.

For a KiteCanvas host of your own, set an `MpvGlClient` as the client of an OpenGL host, or an `MpvPixelClient` as the client of a plain one. To draw into an OpenGL context of your own, use `MpvRenderContext.createOpenGl` of `libmpv-kmp`.

### The background on iOS

iOS allows no drawing in the background. `MpvView` turns the video track off there, so mpv does not decode it, and turns the same track on when the app comes back. The sound goes on. Pass `decodeInBackground = true` to keep the track on.

For sound in the background, the app adds `audio` to `UIBackgroundModes` in its `Info.plist` and sets the category of its `AVAudioSession` to `playback`. Without them, iOS suspends the app and the sound stops.

## The two surfaces of Android

mpv draws into an Android surface either way. What differs is what Android does with the pixels afterwards, and that decides power, latency, what you can draw over the video, and what content is allowed at all.

| | `SurfaceType.Surface` (SurfaceView) | `SurfaceType.Texture` (TextureView) |
|---|---|---|
| Who composites it | The system compositor, often on a hardware overlay plane | Your app's own GPU pass, then the system |
| Power and latency | Lowest. The app never touches the video pixels | One extra copy per frame, about one frame of latency, more memory bandwidth |
| Transforms and animation | No. It is a hole in the view hierarchy | Yes: alpha, scale, rotation, view animations, rounded corners |
| Effects that sample the video (blur, glass) | See nothing where the video is | Work, because the video is a texture in your own rendering |
| Capture (`View.draw`, screenshots of the hierarchy) | Empty | Works |
| HDR and DRM | mpv tone-maps HDR in its own renderer and has no DRM path | The same |
| Z-order | A surface property (`setZOrderMediaOverlay`), not the view tree | The view's place in the tree, like any other view |
| Resize and rotation | Can show a black or stale frame for a moment | Follows the view |
| Requires | Nothing | A hardware accelerated window (the default) |

## The rule

Use `Surface` unless you transform, blur, animate, list or capture the video. Then use `Texture`.

A full-screen player with controls beside the video wants `Surface`, and so do picture-in-picture and TV. A video in a scrolling list, a video that shrinks into a corner, or a player with a frosted panel over the picture wants `Texture`.

## In an Android View

```kotlin
val view = MpvView(context)
view.initialize(MpvOptions(surfaceType = SurfaceType.Texture))
view.playFile(url)
```

## In Compose

`MpvSurface` and `rememberMpv` have the same form in common code for Android, iOS and the desktop JVM:

```kotlin
val mpv = rememberMpv { core -> core.setOption("keep-open", "yes").getOrThrow() }
MpvSurface(mpv, Modifier.fillMaxSize()) { Controls(mpv) }
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }
```

- The last argument, `overlay`, is content over the video. The desktop needs it, because the native surface covers other Compose content there.
- Outside Android, the surface draws as `MpvView` does: [with OpenGL, or with pixel frames](#how-mpvview-draws-outside-android). On the JVM it needs the same `kitecanvas-surface-natives` artifact, and on iOS it turns the video track off in the background.

### More choices on Android

```kotlin
val options = MpvOptions(surfaceType = SurfaceType.Texture)
val mpv = rememberMpv(options)
MpvSurface(mpv, options, Modifier.fillMaxSize())
```

`rememberMpv` starts the core on the main thread. `rememberMpvStartup(options)` starts it on a background thread and answers `MpvStartup.Starting`, then `Ready(mpv)` or `Failed(cause)`; show the surface once it is `Ready`. `MpvSurface(mpv, options)` takes `vo` and `surfaceType` from the options that started the core. The other overload takes both as arguments. A change of `vo` makes a new surface, and the core attaches it with the new output.

`MpvSurface` hosts the same KiteCanvas `KiteSurfaceView` as `MpvView`, through KiteCanvas's `KiteSurface` composable. `SurfaceType.Surface` is a SurfaceView, and `SurfaceType.Texture` is a TextureView. `zOrder` applies to the first only, because a TextureView's place in the tree is its z-order. `isOpaque` applies to both.

`MpvView` hosts its surface in a KiteCanvas `KiteSurfaceView`. Both `MpvView` and `MpvSurface` give the surface to the core through the same `MpvSurfaceClient`.

`MpvPlayer` is the other Compose entry point: it hosts `MpvView` in an `AndroidView`, for an app that wants the view's conveniences (`paused`, `seek`, `tracks`) rather than a bare surface.

## What both do for you

mpv needs three things right, and getting any of them wrong is a black picture rather than an error:

- The surface size on every change, through `android-surface-size`.
- `vo` set back to `null` before the surface is destroyed, or the renderer draws into a dead window.
- No window before one exists: `force-window=no` until the surface is created, or mpv aborts.

`MpvView` and `MpvSurface` both do all three, through the same code. Only the attached surface can resize or detach, so an old surface destroyed during a screen change leaves the new one alone. The sample shows the difference between the two types on a device: the panel at the bottom of each screen is blurred, and the video shows through it only in `Texture` mode.
