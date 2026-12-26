package io.github.yuroyami.libmpv

import kotlin.concurrent.Volatile
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext

/**
 * The thread that takes frames from mpv's software renderer, for the canvas and the views. It hands each new frame to
 * [sink] at the size of the video, and closes in the order mpv needs.
 *
 * Throws [IllegalStateException] when [mpv] is closed or not initialised, and [MpvException] when mpv refuses.
 */
@InternalLibmpvKmpApi
@OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
public class SoftwareRenderLoop(private val mpv: Mpv, private val sink: Sink) : AutoCloseable {
    /** Where the frames go. Every call but [onClosed] comes on the render thread. */
    public interface Sink {
        /** Render the frame with [MpvRenderContext.render], into a buffer of [width] by [height]. An exception ends the loop. */
        public fun onFrame(context: MpvRenderContext, width: Int, height: Int)
        /** A new frame was dropped: nothing shows it, or the video has no size yet. */
        public fun onFrameSkipped() {}
        /** The loop ended by itself. */
        public fun onFailure(message: String)
        /** The loop has stopped after a close, so no other call comes any more. Free the frames here. */
        public fun onClosed()
    }

    private val context: MpvRenderContext
    private val closed = atomic(false)
    private val dispatcher = newSingleThreadContext("mpv-kmp-render")
    private val loop: Job
    private val beforeClose: DisposableHandle

    /** False while nothing shows the video: new frames are skipped, not rendered. */
    @Volatile private var visible = true
    /** Render the current frame again although mpv has no new one: the picture came back on screen. */
    @Volatile private var redraw = false

    init {
        try {
            check(!mpv.isClosed) { "this Mpv is closed" }
            context = MpvRenderContext.createSoftware(mpv)
            // Throws when the core began closing meanwhile; it closes the context itself.
            beforeClose = mpv.onBeforeClose { close() }
        } catch (e: IllegalStateException) {
            dispatcher.close()
            throw e
        } catch (e: MpvException) {
            dispatcher.close()
            throw e
        }
        loop = CoroutineScope(dispatcher).launch { run() }
    }

    /** Tells the loop whether something shows the video. The current frame comes again when it turns true. */
    public fun setVisible(visible: Boolean) {
        if (this.visible == visible) return
        this.visible = visible
        if (visible) redraw()
    }

    /** Hands the current frame to the sink again, also while paused. */
    public fun redraw() {
        redraw = true
        if (!closed.value) context.wakeUp()
    }

    /** Stops the render thread and frees the renderer of mpv. Safe to call twice. */
    override fun close() {
        val first = closed.compareAndSet(expect = false, update = true)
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
            sink.onClosed()
        }
    }

    private fun run() {
        try {
            // Mpv.close() closes the context before this loop, so the loop ends on either.
            while (!closed.value && !context.isClosed) {
                val fresh = context.waitForFrame(timeoutMillis = 100)
                if (!fresh && !redraw) continue
                if (fresh && !visible) {
                    // Off screen: take the frame without the cost of drawing it.
                    skip()
                    continue
                }
                redraw = false
                val width = mpv.getString("dwidth")?.toIntOrNull() ?: 0
                val height = mpv.getString("dheight")?.toIntOrNull() ?: 0
                if (width <= 0 || height <= 0) {
                    // render.h wants a render call for every new frame; with no video size yet, skip it, or mpv stalls.
                    if (fresh) skip()
                    continue
                }
                sink.onFrame(context, width, height)
                if (fresh) context.reportSwap()
            }
        } catch (e: Throwable) {
            // A closed context throws from a call that raced with close(); that is the normal end.
            if (!closed.value) sink.onFailure(e.message ?: e::class.simpleName ?: "the render thread failed")
        }
    }

    private fun skip() {
        context.skipFrame()
        sink.onFrameSkipped()
    }
}
