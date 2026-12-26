# The Compose canvas

Experimental. `MpvCanvas` draws mpv's output as an ordinary Compose image, with no Android view and no surface behind it. Anything Compose can do to a drawing it can do to the video: blur it, rotate it, animate it, clip it, put it in a graphics layer, capture it.

```kotlin
val mpv = rememberMpv(MpvOptions.forCanvas())
val renderer = rememberMpvRenderer(mpv)
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }

MpvCanvas(renderer, Modifier.fillMaxSize().graphicsLayer { rotationZ = angle })
```

```kotlin
implementation("io.github.yuroyami:libmpv-kmp-canvas:0.4.0")
```

On Android the canvas needs API 26. Its version must match `libmpv-kmp`'s: `libmpv_kmp_render.so` links against the `libmpv.so` in the core AAR.

`MpvOptions.forCanvas()` is the whole difference in configuration: it leaves out the window context options, which do not apply when there is no window. Like every core, it starts with `vo=null`. `MpvRenderer` switches `vo` to `libmpv` once its render context exists, so a file started before the renderer keeps its video.

## Platforms

- **Android**: frames come from mpv's `gpu` renderer through OpenGL ES, at the size of the canvas. The rest of this page describes that path. When that path cannot start, because EGL or mpv's render context fails, the renderer takes the pixel path below instead, and `MpvRendererStats.readback` is true.
- **Desktop JVM, macOS and iOS**: frames come from mpv's software renderer, through `MpvRenderContext` of `libmpv-kmp`. Each frame is drawn on the CPU at the size of the video, written into a KiteCanvas `LiveImage`, and scaled by the canvas to fit. Black bars fill the space that the video does not cover. The section [The pixel path](#the-pixel-path) has its cost.

## How a frame gets there

On Android the frames go through a `GpuImage` of KiteCanvas, the drawing library that libmpv-kotlin-multiplatform uses. The `GpuImage` owns the EGL context, the frame buffers and the GL thread. The canvas module keeps only the calls to mpv.

```text
mpv (vo=libmpv) --update callback--> mpv-kmp-render thread --requestFrame--> GpuImage GL thread
                                                                                  | mpv_render_context_update
                                                                                  | MPV_RENDER_UPDATE_FRAME
                                                                                  v
                                             mpv_render_context_render into the GpuImage buffer, report_swap
                                                                                  v
                                             GpuImage --> MpvCanvas draws the newest frame
                                               (API 31+: a hardware bitmap, no copy)
                                               (API 26..30: one copy into a bitmap in CPU memory)
```

On API 31 and later, a buffer is written again only after the UI renderer has finished every draw that showed it. The frame metrics of the window prove that, so the canvas must be in the window of an activity or a dialog. In a window with no frame metrics, such as a `Popup`, each frame is copied into CPU memory instead. Draw each renderer in one place only: one `MpvCanvas`, or one painter of `rememberMpvPainter`.

`rememberMpvPainter(renderer)` gives the same frames as a Compose `Painter`, for an `Image` or a draw of your own. Call `renderer.requestSize(width, height)` with the size that you draw at. `MpvCanvas` does that by itself.

## What it costs

- **One extra GPU pass**, the same as a `TextureView`. The video is composited by the app, not by a hardware overlay plane.
- **A CPU copy per frame below API 31**, because the proof that a buffer is free needs the frame metrics of API 31. `MpvRendererStats.readback` says which path a device is on.
- **Several frames of memory.** The next section counts them.

## Memory, and how to limit it

One frame takes `width * height * 4` bytes. On Android the frames have the size of the canvas, not of the video. On the pixel path they have the size of the video. A renderer keeps several frames:

| Path | Frames in memory | 1280x720 | 1920x1080 | 3840x2160 |
|---|---|---|---|---|
| Android, API 31 and later | 4 GPU buffers | 14 MiB | 32 MiB | 127 MiB |
| Android, API 26 to 30 | 2 buffers, up to 2 copies and 1 bitmap | 18 MiB | 40 MiB | 158 MiB |
| The pixel path | up to 2 frames and 1 image, and 1 more on the JVM | 11 to 14 MiB | 24 to 32 MiB | 95 to 127 MiB |

These numbers come from the code and the formula. They were not measured on a device. They leave out the decoder, mpv's own textures, and the padding that a GPU adds to each row. While the size changes, the old and the new buffers exist together for a moment.

`maxFramePixels` limits the pixels of a frame:

```kotlin
val renderer = rememberMpvRenderer(mpv)
renderer.maxFramePixels = 1280 * 720
MpvCanvas(renderer, Modifier.fillMaxSize())
```

- A frame above the limit is drawn smaller, in the same shape. The canvas keeps its layout size and scales the frame up, so the picture is less sharp.
- By default there is no limit.
- `renderer.stats` has the size of the frames that are drawn, in `width` and `height`.
- For several players, divide one budget between them. For example, four canvases with a limit of `960 * 540` need about as much memory as one canvas of 1920x1080.
- A size above the texture limit of the GPU, or buffers that cannot be allocated, still stop the renderer, and `stats.failure` says why. A limit makes both less likely.

## When a surface is the better choice

A full-screen player that draws nothing over the video should use `MpvView` or `MpvSurface` with `SurfaceType.Surface`: lower power and lower latency. [Choosing a surface](choosing-a-surface.md) compares them. The canvas earns its cost when the video has to be transformed, blurred, captured, or drawn inside a composition that moves.

## Renderer

`vo=libmpv` uses mpv's `gpu` renderer through the render API, and that is the only renderer the canvas has.

`gpu-next` does not drive it. Asked for `vo=gpu-next` with a render context attached, mpv ends up with no video output at all (`current-vo` reads null) and not a single frame arrives. Measured on an Android 15 phone, and on Android 15 and Android 9 emulators. If you want libplacebo's newer renderer, use a surface, not the canvas.

## Hardware decoding

With a surface, `hwdec=mediacodec` renders straight into the window. With the render API there is no window, so mpv's image-reader interop imports each decoded frame as an `EGLImage` into the render context instead. `hwdec=auto` reaches MediaCodec, but as `mediacodec-copy` rather than the zero-copy path: with a render context and no window, that is what mpv picks. So a frame is copied out of the decoder before it reaches the renderer, on top of the canvas's own composition cost. An Android 15 phone and an Android 15 emulator both pick `mediacodec-copy`. An emulator has no hardware decoder, and its software stand-in returns no frame at all here, so the test skips this run on emulators.

## Measured

The runs below play a 320x240 test pattern for four seconds, on a phone and on GitHub's emulators.
They answer what the renderer does, not how fast it is: the picture is small, and nothing draws it
on screen during these runs.

| Runtime | Path | hwdec-current | Frames | Rendered fps | Dropped |
|---|---|---|---|---|---|
| Android 15 phone | zero copy (`wrapHardwareBuffer`) | `mediacodec-copy` | 62 | 15.5 | 0 |
| Android 15 phone | zero copy, `hwdec=no` | `no` | 62 | 15.5 | 0 |
| Android 15 emulator | zero copy (`wrapHardwareBuffer`) | `mediacodec-copy` | 60 | 15.0 | 1 |
| Android 15 emulator | zero copy, `hwdec=no` | `no` | 60 | 15.0 | 1 |
| Android 9 emulator | readback (`glReadPixels`) | `no` | 60 | 15.0 | 1 |
| Android 9 emulator | readback, `hwdec=no` | `no` | 59 | 14.8 | 2 |
| Phone and both emulators | `vo=gpu-next` | none | 0 | 0 | no video output at all |

What this says: the pipeline works on both paths, the readback path costs nothing measurable on a
320x240 picture, and hardware decoding through the render API lands on `mediacodec-copy`. The
renderer skips almost every frame in these runs because nothing is composing: with no `MpvCanvas`
on screen, no slot is ever taken for display, which is the ring doing its job rather than a fault.

**Still missing, and the reason this module is experimental:** a 1080p30 file on a real phone. The
canvas stops being called experimental when that run shows at least 29 frames per second with
fewer than 10 dropped frames over 30 seconds. Shown means drawn by Compose: the sample's `fps` is
frames rendered minus frames skipped. An emulator cannot answer that.

That run is one command with a device plugged in:

```bash
scripts/measure-canvas.sh /path/to/a-1080p30.mp4
```

It builds and installs the sample, plays the file on the canvas screen for 30 seconds, and prints
what the renderer and mpv report, one line a second.

## The pixel path

Outside Android, and on Android when the GPU path cannot start, `MpvRenderer` runs a thread of its own. The thread waits for mpv's next frame and renders it straight into the frame buffer of a `LiveImage`, in the byte order of that buffer (BGRA outside Android, RGBA on Android). `MpvCanvas` draws the image of the last frame.

When the video size changes, the same `LiveImage` takes the new size. The memory of the old size goes with the next draw, so it does not wait for the garbage collector. While the canvas is off screen, the renderer takes each new frame from mpv without rendering it, and renders the current frame again when the canvas comes back.

Every step runs on the CPU. On a MacBook Air M2, on the desktop JVM, one frame of a 1920x1080 4:2:0 file costs:

| Step | Time per frame |
|---|---|
| mpv's software renderer draws the frame | 15 to 17 ms |
| `LiveImage.write` takes the pixels (before 0.4.0) | 1.3 to 1.6 ms |
| `LiveImage` hands the frame to Compose | 0.2 to 0.4 ms |

That is about 17 ms per frame, so a 1080p30 file plays on that Mac with time to spare, and 1080p60 does not. Use the pixel path for video that Compose has to transform, not for a full-screen player.

From 0.4.0 mpv renders into the frame buffer of the image, so the renderer has no array of its own and saves one frame of memory. It saves no measurable time on the JVM: with a flat-colour 1920x1080 clip on the same Mac, rendering and showing a frame took 5.06 ms the old way and 5.09 ms the new way (median of 60 frames each, measured in turn).

Most of the time is mpv's software renderer, which scales the chroma and converts YUV to RGB on the CPU. A flat-colour 4:4:4 clip of the same size renders in about 6 ms.

On the JVM, mpv renders into memory of the render context, aligned to 64 bytes, and the rows are then copied into the app's array. A render that wrote into the array directly would hold the array pinned for the whole render, and on HotSpot before JDK 22 that blocks every garbage collection meanwhile. The copy costs no measurable time: the direct path measured 15 to 18 ms in the same runs.

On macOS and iOS, mpv writes into the array directly. Pinning an array there does not block the garbage collector. The same run on macOS native measured 20 to 33 ms for the render and 28 to 45 ms for `LiveImage.write`, with the numbers rising from round to round. The test binary of Kotlin/Native is a debug build, so the write can be faster in a release app. That has not been measured.

**Still missing:** the same timing on a phone. iOS runs the same code as macOS, but an iPhone has slower cores.
