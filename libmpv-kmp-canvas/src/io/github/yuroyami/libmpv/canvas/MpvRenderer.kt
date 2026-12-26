package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.State
import io.github.yuroyami.libmpv.Mpv
import kotlinx.coroutines.flow.StateFlow

/** What an [MpvRenderer] has done so far. */
public data class MpvRendererStats(
    /** Frames that the renderer published for the canvas. */
    val framesRendered: Long = 0,
    /** Frames that it took from mpv without publishing them, because nothing would draw them. */
    val framesSkipped: Long = 0,
    /**
     * The width of the frames in pixels: the canvas size on Android, the video size elsewhere, or less with
     * [MpvRenderer.maxFramePixels].
     */
    val width: Int = 0,
    /** The height of the frames in pixels. */
    val height: Int = 0,
    /**
     * True when every frame passes through CPU memory: on Android API 26 to 30, on Android when the GPU path could not
     * start, and on every platform outside Android.
     */
    val readback: Boolean = false,
    /** Why the renderer stopped, such as a buffer it could not allocate; null while it runs. */
    val failure: String? = null,
)

/**
 * Renders an [Mpv] into images Compose can draw, on a thread of its own, and only after mpv reports a new frame.
 * One per core; [close] before, or let, `mpv.close()` run it. Create it after `mpv.initialize()`; a closed core is
 * refused with [IllegalStateException].
 *
 * Android renders with OpenGL into the buffers of a KiteCanvas `GpuImage`, at the size that [requestSize] asks for.
 * On API 31 and later the frames stay on the GPU; below, each frame is copied once into CPU memory. The desktop JVM,
 * macOS and iOS render pixel frames with mpv's software renderer at the size of the video, into a KiteCanvas
 * `LiveImage`. Hardware decoding reaches that path through mpv's copy modes, for example `hwdec=videotoolbox-copy`.
 * On Android, when EGL or mpv's render context fails at the start, the renderer takes the pixel path too, and
 * [MpvRendererStats.readback] is true.
 */
public expect class MpvRenderer(mpv: Mpv) : AutoCloseable {
    /** The core that this renderer draws. */
    public val mpv: Mpv

    /** Grows by one for each published frame. [MpvCanvas] reads it, so it draws again for each frame. */
    public val frameNumber: State<Long>

    /** The counters of this renderer, updated after each frame. */
    public val stats: StateFlow<MpvRendererStats>

    /**
     * The most pixels that one frame may have. A larger frame is drawn smaller, in the same shape, and [MpvCanvas]
     * scales it up, so a lower value saves memory and costs sharpness. [MpvRendererStats] has the size that is used.
     * The default is [Int.MAX_VALUE], which limits nothing. Throws [IllegalArgumentException] for 0 or less.
     */
    public var maxFramePixels: Int

    /**
     * Asks for frames of this size. On Android the current frame is drawn again at the new size, also while paused.
     * A width or a height of 0 or less keeps the current size, and frames keep flowing. Elsewhere frames keep the
     * size of the video, and the canvas scales them, so the call changes nothing. [maxFramePixels] limits both.
     */
    public fun requestSize(width: Int, height: Int)

    /** Off screen, the renderer takes each new frame from mpv without rendering it. For [MpvCanvas]. */
    internal fun setVisible(visible: Boolean)

    /** Stops the render thread and frees the render context. Every call returns only once that is done. */
    override fun close()
}

/** A step of the renderer that failed, such as a render context that mpv refused. */
public class MpvRendererException(message: String) : RuntimeException(message)
