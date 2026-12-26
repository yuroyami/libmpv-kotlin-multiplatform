package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import io.github.yuroyami.kitecanvas.pixels.compose.LiveImage
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvException
import io.github.yuroyami.libmpv.MpvRenderContext
import io.github.yuroyami.libmpv.MpvResult
import io.github.yuroyami.libmpv.SoftwareRenderLoop
import kotlin.concurrent.Volatile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Pixel frames: mpv's software renderer at the video size, straight into the frame buffer of a KiteCanvas `LiveImage`.
 *
 * The image takes a frame of any size, and it never frees or changes a frame while a draw holds it.
 */
@OptIn(InternalLibmpvKmpApi::class)
internal class PixelFrames(mpv: Mpv) : RendererFrames, SoftwareRenderLoop.Sink {
    private val frameNumberState = mutableLongStateOf(0L)
    override val frameNumber: State<Long> get() = frameNumberState
    private val statsFlow = MutableStateFlow(MpvRendererStats(readback = true))
    override val stats: StateFlow<MpvRendererStats> get() = statsFlow

    /** The newest frame, for the canvas to draw. */
    internal val image: LiveImage = LiveImage(opaque = true)

    @Volatile private var maxPixels = Int.MAX_VALUE
    override var maxFramePixels: Int
        get() = maxPixels
        set(value) {
            checkMaxFramePixels(value)
            if (value == maxPixels) return
            maxPixels = value
            loop.redraw()
        }

    // Last, because the first frame can come before the constructor returns.
    private val loop: SoftwareRenderLoop = try {
        SoftwareRenderLoop(mpv, this)
    } catch (e: MpvException) {
        throw MpvRendererException("mpv refused the render context: ${e.message}")
    }

    override fun requestSize(width: Int, height: Int) {
        // Frames keep the size of the video, and the canvas scales them.
    }

    override fun setVisible(visible: Boolean): Unit = loop.setVisible(visible)

    override fun close(): Unit = loop.close()

    override fun onFrame(context: MpvRenderContext, width: Int, height: Int) {
        val size = limitFrame(width, height, maxPixels)
        // mpv renders into the frame buffer of the image, in its byte order, so the frame is not copied again.
        image.write(size.width, size.height) { pixels ->
            val frame = context.render(pixels)
            if (frame is MpvResult.Fail) error("mpv could not render a ${size.width}x${size.height} frame: ${frame.error}")
        }
        frameNumberState.longValue += 1
        statsFlow.value = statsFlow.value.copy(framesRendered = frameNumberState.longValue, width = size.width, height = size.height)
    }

    override fun onFrameSkipped() {
        statsFlow.value = statsFlow.value.copy(framesSkipped = statsFlow.value.framesSkipped + 1)
    }

    override fun onFailure(message: String) {
        statsFlow.value = statsFlow.value.copy(failure = message)
    }

    override fun onClosed(): Unit = image.close()
}
