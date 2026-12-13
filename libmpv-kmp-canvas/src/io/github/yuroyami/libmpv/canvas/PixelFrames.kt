package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.ImageBitmap
import io.github.yuroyami.kitecanvas.pixels.compose.LiveImage
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvException
import io.github.yuroyami.libmpv.MpvRenderContext
import io.github.yuroyami.libmpv.MpvResult
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext

/**
 * Pixel frames: mpv's software renderer at the video size, straight into the frame buffer of a KiteCanvas `LiveImage`.
 *
 * A new video size makes a new image. The replaced image is closed two draws later, so no draw that the UI still
 * records or replays uses it. The draws and the swap of the image take one lock, so [close] never frees an image
 * that a draw holds.
 */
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

    // Guards image, replaced and unused. The render thread swaps the image, and the draws read it.
    private val lock = SynchronizedObject()
    private var image: LiveImage? = null
    // Replaced since the last draw: the frame that the UI shows now may still use them.
    private var replaced = ArrayList<LiveImage>()
    // Replaced before the last draw: closed at the next draw.
    private var unused = ArrayList<LiveImage>()

    /** False while the canvas is off screen: new frames are skipped, not rendered. */
    @Volatile private var visible = true
    /** Render the current frame again although mpv has no new one: the canvas came back on screen. */
    @Volatile private var redraw = false

    /** The images made and closed so far, for the tests. */
    internal val imagesMade = AtomicInt(0)
    internal val imagesClosed = AtomicInt(0)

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

    override fun setVisible(visible: Boolean) {
        if (this.visible == visible) return
        this.visible = visible
        if (visible) {
            redraw = true
            context.wakeUp()
        }
    }

    override fun currentFrame(): ImageBitmap? = synchronized(lock) { nextDraw() }

    override fun drawFrame(draw: (ImageBitmap) -> Unit) {
        synchronized(lock) { nextDraw()?.let(draw) }
    }

    // Under the lock. Each draw closes the images that no draw has used since the one before it.
    private fun nextDraw(): ImageBitmap? {
        if (unused.isNotEmpty()) {
            unused.forEach(::closeImage)
            unused.clear()
        }
        val swap = unused
        unused = replaced
        replaced = swap
        return image?.bitmap
    }

    private fun closeImage(image: LiveImage) {
        image.close()
        imagesClosed.incrementAndFetch()
    }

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
        if (first) {
            dispatcher.close()
            // No draw runs while the lock is held, and the next one finds no image.
            synchronized(lock) {
                (replaced + unused + listOfNotNull(image)).forEach(::closeImage)
                replaced.clear()
                unused.clear()
                image = null
            }
        }
    }

    private fun renderLoop() {
        try {
            // Mpv.close() closes the context before this renderer, so the loop ends on either.
            while (!closed.load() && !context.isClosed) {
                val fresh = context.waitForFrame(timeoutMillis = 100)
                if (!fresh && !redraw) continue
                if (fresh && !visible) {
                    // Off screen: take the frame without the cost of drawing it.
                    context.skipFrame()
                    statsFlow.value = statsFlow.value.copy(framesSkipped = statsFlow.value.framesSkipped + 1)
                    continue
                }
                redraw = false
                val width = mpv.getString("dwidth")?.toIntOrNull() ?: 0
                val height = mpv.getString("dheight")?.toIntOrNull() ?: 0
                if (width <= 0 || height <= 0) {
                    // render.h wants a render call for every new frame; with no video size yet, skip it, or mpv stalls.
                    if (fresh) {
                        context.skipFrame()
                        statsFlow.value = statsFlow.value.copy(framesSkipped = statsFlow.value.framesSkipped + 1)
                    }
                    continue
                }
                val current = synchronized(lock) { image }
                val target = if (current != null && current.width == width && current.height == height) {
                    current
                } else {
                    imagesMade.incrementAndFetch()
                    LiveImage(width, height, opaque = true)
                }
                // mpv renders into the frame buffer of the image, in its byte order, so the frame is not copied again.
                try {
                    target.write { pixels ->
                        val frame = context.render(pixels)
                        if (frame is MpvResult.Fail) error("mpv could not render a ${width}x$height frame: ${frame.error}")
                    }
                } catch (e: Throwable) {
                    // No draw has seen a new image yet, so it can go at once.
                    if (target !== current) closeImage(target)
                    throw e
                }
                if (target !== current) {
                    synchronized(lock) {
                        current?.let(replaced::add)
                        image = target
                    }
                }
                if (fresh) context.reportSwap()
                frameNumberState.longValue += 1
                statsFlow.value = statsFlow.value.copy(framesRendered = frameNumberState.longValue, width = width, height = height)
            }
        } catch (e: Throwable) {
            // A closed context throws from a call that raced with close(); that is the normal end.
            if (!closed.load()) statsFlow.value = statsFlow.value.copy(failure = e.message ?: e::class.simpleName)
        }
    }
}
