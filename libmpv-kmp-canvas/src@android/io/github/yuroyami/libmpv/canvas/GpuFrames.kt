package io.github.yuroyami.libmpv.canvas

import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import io.github.yuroyami.kitecanvas.surface.GlSurface
import io.github.yuroyami.kitecanvas.surface.GlSurfaceClient
import io.github.yuroyami.kitecanvas.surface.compose.GpuImage
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The GPU path: mpv renders into the buffers of a KiteCanvas [GpuImage], which Compose draws as bitmaps. The image
 * owns the EGL context, the buffers and the GL thread; this class keeps only the mpv calls. Throws
 * [MpvRendererException] when the context or mpv's render context cannot start.
 */
@OptIn(InternalLibmpvKmpApi::class)
internal class GpuFrames(private val mpv: Mpv) : RendererFrames {
    private val frameNumberState = mutableLongStateOf(0L)
    override val frameNumber: State<Long> get() = frameNumberState
    private val statsFlow = MutableStateFlow(MpvRendererStats())
    override val stats: StateFlow<MpvRendererStats> get() = statsFlow
    private val main = Handler(Looper.getMainLooper())
    private val closed = AtomicBoolean(false)
    private val started = CountDownLatch(1)
    private val gone = CountDownLatch(1)
    @Volatile private var startError: Throwable? = null
    @Volatile private var beforeClose: DisposableHandle? = null

    /** The size the canvas asked for, before [maxFramePixels]. 0 until it asks. Main thread only. */
    private var askedWidth = 0
    private var askedHeight = 0

    @Volatile private var maxPixels = Int.MAX_VALUE
    override var maxFramePixels: Int
        get() = maxPixels
        set(value) {
            checkMaxFramePixels(value)
            if (value == maxPixels) return
            maxPixels = value
            onMain { requestSize(askedWidth, askedHeight) }
        }

    /** The size of the frames; 0 until the canvas asks for one. Frames are drawn only once it is set. */
    @Volatile private var width = 0
    @Volatile private var height = 0

    /** Draw the current frame again although mpv has no new one: the target changed. */
    @Volatile private var redraw = false

    /** False while the canvas is off screen: new frames are skipped, not rendered. */
    @Volatile private var visible = true

    // Set and read on the GL thread only.
    private var handle = 0L
    private var maxSize = 0
    private var rendered = 0L
    private var skipped = 0L
    private var waiter: Thread? = null
    @Volatile private var waiting = false

    private val image: GpuImage

    init {
        check(!mpv.isClosed) { "this Mpv is closed" }
        // The image needs a size before the canvas has one; requestSize gives it the real size.
        image = GpuImage(PROBE_SIZE, PROBE_SIZE, Client())
        // An interrupt must not end this wait while the GL thread still starts.
        val ready = started.awaitUninterruptibly(START_TIMEOUT_MS)
        val error = startError ?: if (!ready) MpvRendererException("no OpenGL ES context in $START_TIMEOUT_MS ms") else null
        if (error != null) {
            closed.set(true)
            image.close()
            throw error
        }
        statsFlow.value = MpvRendererStats(readback = !image.staysOnGpu)
        // The core starts with vo=null; libmpv can open only now that the render context exists.
        mpv.setString("vo", "libmpv")
    }

    override fun requestSize(width: Int, height: Int) {
        onMain { resize(width, height) }
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() === Looper.getMainLooper()) action() else main.post(action)
    }

    private fun resize(askedWidth: Int, askedHeight: Int) {
        if (closed.get() || askedWidth <= 0 || askedHeight <= 0) return
        this.askedWidth = askedWidth
        this.askedHeight = askedHeight
        val (width, height) = limitFrame(askedWidth, askedHeight, maxPixels)
        if (maxSize in 1 until maxOf(width, height)) {
            statsFlow.value = statsFlow.value.copy(failure = "${width}x$height is above the GPU's texture limit of $maxSize")
            close()
            return
        }
        val first = this.width == 0
        this.width = width
        this.height = height
        try {
            image.resize(width, height)
        } catch (e: RuntimeException) {
            // The buffers of this size cannot be made: stop this renderer, not the app.
            statsFlow.value = statsFlow.value.copy(failure = e.message ?: e::class.java.simpleName)
            close()
            return
        }
        // A first size equal to the start size changes nothing in the image, so ask for the frame here.
        if (first) {
            redraw = true
            image.requestFrame()
        }
    }

    override fun setVisible(visible: Boolean) {
        if (this.visible == visible) return
        this.visible = visible
        // Back on screen: draw the current frame now, not at the next one mpv sends.
        if (visible && !closed.get()) {
            redraw = true
            image.requestFrame()
        }
    }

    /** The image, for the painter of the canvas. */
    val gpuImage: GpuImage get() = image

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            // Unhook from the core, so it stops holding a closed renderer and its buffers.
            beforeClose?.dispose()
            // Freeing the context under vo=libmpv makes mpv drop the video track, so the output goes first,
            // while the GL thread still serves mpv. A core that has closed throws; nothing is lost then.
            runCatching { mpv.setString("vo", "null") }
            // Waits until the client has freed mpv's render context on the GL thread.
            image.close()
        }
        // A second caller waits too: Mpv.close() must not destroy the core before the context is gone.
        gone.awaitUninterruptibly()
    }

    /**
     * Stops this renderer rather than the app. close() must not run on the GL thread, which it waits for, and it sets
     * vo=null before the context goes, so the core keeps its video track (#93).
     */
    private fun stopAfter(failure: String) {
        if (statsFlow.value.failure != null) return
        statsFlow.value = statsFlow.value.copy(failure = failure)
        main.post { close() }
    }

    private inner class Client : GlSurfaceClient {
        override fun onContextReady(surface: GlSurface) {
            // A second context comes after a loss, which has already stopped this renderer.
            if (gone.count == 0L) return
            try {
                // Inside the core's call gate, so the core cannot be destroyed while the context is made.
                mpv.withNativeHandle { core ->
                    val created = MpvRenderNative.create(core)
                    try {
                        beforeClose = mpv.onBeforeClose { close() }
                    } catch (e: IllegalStateException) {
                        // The core began closing meanwhile: free the context while the core is still alive.
                        MpvRenderNative.destroy(created)
                        throw e
                    }
                    handle = created
                }
                val limits = IntArray(1)
                GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, limits, 0)
                maxSize = limits[0]
                startWaiter(surface)
            } catch (t: Throwable) {
                startError = t
                gone.countDown()
            } finally {
                started.countDown()
            }
        }

        override fun onSurfaceResized(surface: GlSurface) {
            // mpv does not know the target changed, so the current frame is drawn again unasked.
            redraw = true
            surface.requestFrame()
        }

        override fun onDrawFrame(surface: GlSurface): Boolean {
            val native = handle
            if (native == 0L) return false
            try {
                val newFrame = MpvRenderNative.update(native) and MpvRenderNative.UPDATE_FRAME != 0
                // After a failure, frames are only handed back until close() frees the context.
                if (width == 0 || !visible || statsFlow.value.failure != null) {
                    // render.h wants a render call for every new frame. With nowhere to draw yet, or off screen, skip
                    // it, or mpv stalls.
                    if (newFrame) {
                        MpvRenderNative.skip(native)
                        skipped++
                        publishStats(surface)
                    }
                    return false
                }
                if (!newFrame && !redraw) return false
                redraw = false
                MpvRenderNative.render(native, surface.framebuffer, surface.widthPx, surface.heightPx)
                rendered++
                frameNumberState.longValue = rendered
                publishStats(surface)
                return true
            } catch (e: Throwable) {
                stopAfter(e.message ?: e::class.java.simpleName)
                return false
            }
        }

        override fun onContextGone(surface: GlSurface, isCurrent: Boolean) {
            // mpv asks for its render context to be freed before its core. With no current context, Android ignores the
            // GL calls of that. mpv then has nothing to draw into, so the renderer stops.
            if (!isCurrent && !closed.get()) stopAfter("the system took the OpenGL ES context")
            val native = handle
            handle = 0L
            try {
                stopWaiter(native)
            } finally {
                if (native != 0L) MpvRenderNative.destroy(native)
                gone.countDown()
            }
        }

        override fun onContextFailed(cause: Throwable) {
            if (gone.count == 0L) return
            startError = MpvRendererException("no OpenGL ES context: ${cause.message ?: cause::class.java.simpleName}")
            started.countDown()
            gone.countDown()
        }

        private fun publishStats(surface: GlSurface) {
            statsFlow.value = statsFlow.value.copy(
                framesRendered = rendered,
                framesSkipped = skipped,
                width = surface.widthPx,
                height = surface.heightPx,
            )
        }
    }

    /** mpv's update callback cannot call into Kotlin, so this thread waits for it and asks the image for a frame. */
    private fun startWaiter(surface: GlSurface) {
        val native = handle
        waiting = true
        waiter = Thread({
            while (waiting) {
                if (MpvRenderNative.waitUpdate(native, 100) && waiting) surface.requestFrame()
            }
        }, "mpv-kmp-render").apply { start() }
    }

    private fun stopWaiter(native: Long) {
        val thread = waiter ?: return
        waiter = null
        waiting = false
        MpvRenderNative.wake(native)
        thread.joinUninterruptibly()
    }

    private companion object {
        const val PROBE_SIZE = 16
        const val START_TIMEOUT_MS = 5_000L
    }
}
