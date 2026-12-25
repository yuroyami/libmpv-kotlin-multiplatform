package io.github.yuroyami.libmpv.canvas

import android.opengl.GLES20
import io.github.yuroyami.kitecanvas.surface.EglOffscreenGl
import io.github.yuroyami.kitecanvas.surface.GlSurface
import io.github.yuroyami.kitecanvas.surface.GlSurfaceClient
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The render calls of the GPU path into an offscreen KiteCanvas context, with a pixel read after each frame, so a
 * test can look at what mpv actually drew on any API level. The flip is the same as for the buffers of `GpuImage`.
 */
@OptIn(InternalLibmpvKmpApi::class)
internal class ProbeRenderer(mpv: Mpv, private val width: Int, private val height: Int) : AutoCloseable {

    /** The colour at the middle of the newest frame, as ARGB, or null before the first one. */
    val centrePixel: StateFlow<Int?> field = MutableStateFlow(null)

    /** The colours a quarter and three quarters of the way down the newest frame, as ARGB. */
    val topAndBottom: StateFlow<Pair<Int, Int>?> field = MutableStateFlow(null)

    private val started = CountDownLatch(1)
    @Volatile private var startError: Throwable? = null
    private val mpvHandle = mpv.nativeHandle
    private val buffer: ByteBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())

    // Set and read on the GL thread, except running.
    private var handle = 0L
    @Volatile private var running = true
    private var waiter: Thread? = null

    private val gl = EglOffscreenGl(Client(), width, height)

    init {
        check(started.await(10, TimeUnit.SECONDS)) { "no OpenGL ES context" }
        startError?.let { gl.close(); throw it }
        // As MpvRenderer does: the core starts with vo=null, and libmpv can open only once a render context exists.
        mpv.setString("vo", "libmpv")
    }

    private inner class Client : GlSurfaceClient {
        override fun onContextReady(surface: GlSurface) {
            try {
                handle = MpvRenderNative.create(mpvHandle)
                val native = handle
                waiter = Thread({
                    while (running) if (MpvRenderNative.waitUpdate(native, 100) && running) surface.requestFrame()
                }, "mpv-kmp-probe").apply { start() }
            } catch (t: Throwable) {
                startError = t
            } finally {
                started.countDown()
            }
        }

        override fun onSurfaceResized(surface: GlSurface) = Unit

        override fun onDrawFrame(surface: GlSurface): Boolean {
            if (handle == 0L) return false
            if (MpvRenderNative.update(handle) and MpvRenderNative.UPDATE_FRAME == 0) return false
            MpvRenderNative.render(handle, surface.framebuffer, width, height)
            buffer.rewind()
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
            centrePixel.value = pixelAt(width / 2, height / 2)
            topAndBottom.value = pixelAt(width / 2, height / 4) to pixelAt(width / 2, height * 3 / 4)
            return true
        }

        override fun onContextGone(surface: GlSurface, isCurrent: Boolean) {
            val native = handle
            handle = 0L
            running = false
            if (native != 0L) {
                MpvRenderNative.wake(native)
                waiter?.join()
                MpvRenderNative.destroy(native)
            }
        }
    }

    /**
     * The pixel at column [x], row [y] counted from the top, packed as ARGB from the RGBA the read gives, with the
     * alpha mpv wrote. The read starts at the bottom row, and mpv flips for that, so row 0 is the bottom of the picture.
     */
    private fun pixelAt(x: Int, y: Int): Int {
        val offset = ((height - 1 - y) * width + x) * 4
        fun byteAt(i: Int) = buffer.get(offset + i).toInt() and 0xff
        return (byteAt(3) shl 24) or (byteAt(0) shl 16) or (byteAt(1) shl 8) or byteAt(2)
    }

    override fun close() {
        gl.close()
    }
}
