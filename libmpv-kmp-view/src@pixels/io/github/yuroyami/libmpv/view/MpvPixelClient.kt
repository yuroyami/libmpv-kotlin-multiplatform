package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.surface.PlatformSurface
import io.github.yuroyami.kitecanvas.surface.SurfaceClient
import io.github.yuroyami.kitecanvas.surface.SurfaceSize
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.kitecanvas.surface.pixels.PixelSurfaceClient
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvException
import io.github.yuroyami.libmpv.MpvRenderContext
import io.github.yuroyami.libmpv.MpvResult
import io.github.yuroyami.libmpv.SoftwareRenderLoop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What an [MpvPixelClient] has done so far. [failure] says why it stopped, or is null while it works.
 *
 * @property framesShown The frames that mpv drew for the view.
 * @property framesSkipped The frames that passed while no surface was ready.
 * @property width The width of the last frame.
 * @property height The height of the last frame.
 * @property failure Why the renderer stopped.
 */
public data class MpvViewStats(
    val framesShown: Long = 0,
    val framesSkipped: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val failure: String? = null,
)

/**
 * Shows the video of [mpv] on a KiteCanvas host view, from frames that mpv draws in system memory. `MpvView` puts one on a
 * host for you. Use this class for a host of your own, such as the `KiteSurface` composable.
 *
 * [mpv] has to be initialised, and one core takes one renderer at a time. Frames keep the size of the video, and the
 * host scales them. While no surface is ready, the frames are skipped at almost no cost.
 *
 * Take the client off its host, then [close] it. Closing the core closes it too. The core keeps its video track, so a new
 * client on the same core shows the picture again.
 *
 * Throws [IllegalStateException] when [mpv] is closed or not initialised, and [MpvException] when mpv refuses the renderer.
 *
 * @property mpv The core whose video it shows.
 */
@OptIn(InternalLibmpvKmpApi::class)
public class MpvPixelClient(public val mpv: Mpv, scale: FrameScale = FrameScale.Fit) : SurfaceClient, AutoCloseable {
    private val pixels = PixelSurfaceClient(scale)
    private val statsFlow = MutableStateFlow(MpvViewStats())

    /** The counters and the failure, updated with each frame. */
    public val stats: StateFlow<MpvViewStats> = statsFlow.asStateFlow()

    private val loop = SoftwareRenderLoop(mpv, Frames())

    init {
        loop.setVisible(false)
    }

    /** True: the frames reach the surface through its canvas. */
    override val drawsWithCanvas: Boolean get() = true

    /** The host calls this when the surface can be drawn on. */
    override fun onSurfaceReady(surface: PlatformSurface, size: SurfaceSize) {
        pixels.onSurfaceReady(surface, size)
        loop.setVisible(true)
    }

    /** The host calls this when the surface has a new size. */
    override fun onSurfaceResized(surface: PlatformSurface, size: SurfaceSize): Unit = pixels.onSurfaceResized(surface, size)

    /** The host calls this when the system asks for the picture again. */
    override fun onSurfaceRedrawNeeded(surface: PlatformSurface): Unit = pixels.onSurfaceRedrawNeeded(surface)

    /** The host calls this before the surface goes away. */
    override fun onSurfaceGone(surface: PlatformSurface) {
        loop.setVisible(false)
        pixels.onSurfaceGone(surface)
    }

    /** Stops the render thread, then frees the frames. Safe to call twice. */
    override fun close(): Unit = loop.close()

    /** The render thread's side. It draws into one buffer, which the pixel client copies. */
    private inner class Frames : SoftwareRenderLoop.Sink {
        private var buffer: PixelBuffer? = null

        override fun onFrame(context: MpvRenderContext, width: Int, height: Int) {
            val target = buffer?.takeIf { it.width == width && it.height == height }
                ?: PixelBuffer.ofInts(IntArray(width * height), width, height, AlphaKind.Opaque).also { buffer = it }
            when (val frame = context.render(target)) {
                is MpvResult.Ok -> pixels.write(frame.value)
                is MpvResult.Fail -> error("mpv could not render a ${width}x$height frame: ${frame.error}")
            }
            statsFlow.value = statsFlow.value.copy(framesShown = statsFlow.value.framesShown + 1, width = width, height = height)
        }

        override fun onFrameSkipped() {
            statsFlow.value = statsFlow.value.copy(framesSkipped = statsFlow.value.framesSkipped + 1)
        }

        override fun onFailure(message: String) {
            statsFlow.value = statsFlow.value.copy(failure = message)
        }

        override fun onClosed(): Unit = pixels.close()
    }
}
