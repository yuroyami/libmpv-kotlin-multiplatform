package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.ImageBitmap
import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.PixelLayout
import io.github.yuroyami.kitecanvas.pixels.compose.LiveImage
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvException
import io.github.yuroyami.libmpv.MpvRenderContext
import io.github.yuroyami.libmpv.MpvResult
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext

/** Pixel frames: mpv's software renderer at the video size, into a KiteCanvas `LiveImage`. */
@OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class, ExperimentalAtomicApi::class)
internal class PixelFrames(private val mpv: Mpv) : RendererFrames {
    private val frameNumberState = mutableLongStateOf(0L)
    override val frameNumber: State<Long> get() = frameNumberState
    private val statsFlow = MutableStateFlow(MpvRendererStats(readback = true))
    override val stats: StateFlow<MpvRendererStats> get() = statsFlow

    private val context: MpvRenderContext
    private val closed = AtomicBoolean(false)
    private val dispatcher = newSingleThreadContext("mpv-kmp-render")
    private val loop: Job
    private val beforeClose: DisposableHandle

    /** The image of the newest frame. The render thread replaces it when the video size changes. */
    @Volatile private var image: LiveImage? = null

    init {
        check(!mpv.isClosed) { "this Mpv is closed" }
        try {
            context = MpvRenderContext.createSoftware(mpv)
        } catch (e: MpvException) {
            dispatcher.close()
            throw MpvRendererException("mpv refused the render context: ${e.message}")
        } catch (e: IllegalStateException) {
            dispatcher.close()
            throw e
        }
        beforeClose = try {
            mpv.onBeforeClose { close() }
        } catch (e: IllegalStateException) {
            // The core began closing meanwhile; it closes the context itself.
            dispatcher.close()
            throw e
        }
        loop = CoroutineScope(dispatcher).launch { renderLoop() }
    }

    override fun requestSize(width: Int, height: Int) {
        // Frames keep the size of the video, and the canvas scales them.
    }

    override fun currentFrame(): ImageBitmap? = image?.bitmap

    override fun close() {
        val first = closed.compareAndSet(false, true)
        if (first) {
            beforeClose.dispose()
            // Sets vo=null, wakes the render thread and waits for its call into mpv, then frees the context.
            context.close()
        }
        // A second caller waits too: Mpv.close() must not destroy the core before the loop has stopped.
        // An interrupt must not end this wait, or the core is destroyed under the loop and its thread leaks.
        runBlockingUninterruptibly { loop.join() }
        if (first) dispatcher.close()
    }

    private fun renderLoop() {
        var target: PixelBuffer? = null
        try {
            // Mpv.close() closes the context before this renderer, so the loop ends on either.
            while (!closed.load() && !context.isClosed) {
                if (!context.waitForFrame(timeoutMillis = 100)) continue
                val width = mpv.getString("dwidth")?.toIntOrNull() ?: 0
                val height = mpv.getString("dheight")?.toIntOrNull() ?: 0
                if (width <= 0 || height <= 0) {
                    // render.h wants a render call for every new frame; with no video size yet, skip it, or mpv stalls.
                    context.skipFrame()
                    statsFlow.value = statsFlow.value.copy(framesSkipped = statsFlow.value.framesSkipped + 1)
                    continue
                }
                if (target == null || target.width != width || target.height != height) {
                    target = PixelBuffer.ofBytes(ByteArray(width * height * 4), width, height, PIXEL_FRAME_LAYOUT, AlphaKind.Opaque)
                    image = LiveImage(width, height, opaque = true)
                }
                when (val frame = context.render(target)) {
                    is MpvResult.Ok -> image?.write(frame.value)
                    is MpvResult.Fail -> error("mpv could not render a ${width}x$height frame: ${frame.error}")
                }
                context.reportSwap()
                frameNumberState.longValue += 1
                statsFlow.value = statsFlow.value.copy(framesRendered = frameNumberState.longValue, width = width, height = height)
            }
        } catch (e: Throwable) {
            // A closed context throws from a call that raced with close(); that is the normal end.
            if (!closed.load()) statsFlow.value = statsFlow.value.copy(failure = e.message ?: e::class.simpleName)
        }
    }

}

/** The byte order of the frame buffer of a LiveImage on this platform, so LiveImage.write copies without converting. */
internal expect val PIXEL_FRAME_LAYOUT: PixelLayout
