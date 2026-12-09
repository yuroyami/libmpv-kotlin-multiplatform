package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.PixelLayout
import io.github.yuroyami.libmpv.jni.MpvNative
import io.github.yuroyami.libmpv.jni.MpvNativeApi
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.DisposableHandle

/**
 * mpv's render API on one core: mpv draws each video frame into pixels that the caller owns.
 *
 * This is mpv's software renderer, which every build of the library has. It needs no window and no GPU.
 * It is slow: colour conversion, scaling and subtitles run on one CPU thread. Use it for a first picture,
 * a fallback, a thumbnail or a test.
 *
 * Create it with [createSoftware] after [Mpv.initialize]. It sets `vo` to `libmpv`, and [close] sets `vo`
 * back to `null` before it frees the context. Free it before the core, or let [Mpv.close] close it first.
 *
 * A typical render loop runs on one thread of its own:
 * ```kotlin
 * val context = MpvRenderContext.createSoftware(mpv)
 * val frame = PixelBuffer.ofBytes(ByteArray(w * h * 4), w, h, PixelLayout.BgraBytes, AlphaKind.Opaque)
 * while (running) {
 *     if (!context.waitForFrame(timeoutMillis = 100)) continue
 *     context.render(frame).getOrThrow()
 *     show(frame)
 *     context.reportSwap()
 * }
 * context.close()
 * ```
 *
 * [waitForFrame], [render], [skipFrame] and [reportSwap] run on one thread at a time. [wakeUp] and [close]
 * run on any thread. A call after [close] throws [IllegalStateException], except [waitForFrame].
 */
@OptIn(MpvNativeApi::class, InternalLibmpvKmpApi::class)
public class MpvRenderContext private constructor(private val mpv: Mpv, private val render: Long) : AutoCloseable {

    private val gate = CallGate()
    private val closing = atomic(false)
    private var beforeClose: DisposableHandle? = null

    /** True once [close] has started. */
    public val isClosed: Boolean get() = closing.value

    /**
     * Waits up to [timeoutMillis] for mpv to ask for a redraw. Returns true when mpv has a new frame for
     * [render] or [skipFrame]. Returns false when the time ran out, when [wakeUp] ended the wait, when mpv
     * only asked for a redraw of the same frame, or once the context is closed.
     *
     * Render or skip every new frame: `render.h` says that mpv can stall until the frame is taken.
     */
    public fun waitForFrame(timeoutMillis: Int): Boolean {
        if (closing.value || !gate.enter()) return false
        try {
            if (closing.value) return false
            return MpvNative.renderWait(render, timeoutMillis.coerceAtLeast(0)) and UPDATE_FRAME != 0L
        } finally {
            gate.leave()
        }
    }

    /** Ends a [waitForFrame] that runs on another thread, which then returns false. */
    public fun wakeUp() {
        gate.callIfOpen { MpvNative.renderWake(render) }
    }

    /**
     * Renders the current frame into [target] and returns a view of the same pixels marked [AlphaKind.Opaque].
     *
     * mpv scales the video to the size of [target] and adds black bars when the aspect ratio differs. It writes
     * the colour bytes in the order of `target.layout` and leaves the fourth byte undefined, which is why the
     * result is opaque. Before the first video frame, the result is black. The call does not wait for the
     * display time of the frame.
     *
     * Every layout of [PixelLayout] works. [PixelLayout.ArgbInt] is written as little-endian bytes, which every
     * platform of this library is. The row stride must be a multiple of four bytes, and the array must also hold
     * the bytes after the last row up to a full stride: mpv may write there. Other targets give
     * [MpvError.INVALID_PARAMETER].
     */
    public fun render(target: PixelBuffer): MpvResult<PixelBuffer> {
        val bytesPerElement = if (target.layout == PixelLayout.ArgbInt) 4 else 1
        val offset = target.offset.toLong() * bytesPerElement
        val stride = target.rowStride.toLong() * bytesPerElement
        val arrayBytes = if (target.layout == PixelLayout.ArgbInt) target.ints.size.toLong() * 4 else target.bytes.size.toLong()
        if (target.width == 0 || target.height == 0) return MpvResult.Fail(MpvError.INVALID_PARAMETER, "$target has no pixels")
        if (offset % 4 != 0L || stride % 4 != 0L) {
            return MpvResult.Fail(MpvError.INVALID_PARAMETER, "$target starts or strides off a four byte boundary")
        }
        if (offset + stride * target.height > arrayBytes || stride > Int.MAX_VALUE) {
            return MpvResult.Fail(MpvError.INVALID_PARAMETER, "$target has no room for a full stride after its last row")
        }
        val format = formatOf(target.layout)
        val code = gate.call {
            if (target.layout == PixelLayout.ArgbInt) {
                MpvNative.renderFrameInts(render, target.width, target.height, format, target.ints, offset.toInt(), stride.toInt())
            } else {
                MpvNative.renderFrame(render, target.width, target.height, format, target.bytes, offset.toInt(), stride.toInt())
            }
        }
        if (code < 0) return MpvResult.Fail(MpvError.of(code), "render into $target")
        val frame = if (target.layout == PixelLayout.ArgbInt) {
            PixelBuffer.ofInts(target.ints, target.width, target.height, AlphaKind.Opaque, target.rowStride, target.offset)
        } else {
            PixelBuffer.ofBytes(target.bytes, target.width, target.height, target.layout, AlphaKind.Opaque, target.rowStride, target.offset)
        }
        return MpvResult.Ok(frame)
    }

    /** Takes the new frame without drawing it, for a frame that has nowhere to go. */
    public fun skipFrame(): MpvResult<Unit> = gate.call { unitResult(MpvNative.renderSkip(render)) }

    /** Tells mpv that the last rendered frame is on screen now. mpv uses it for its frame timing. */
    public fun reportSwap() {
        gate.call { MpvNative.renderReportSwap(render) }
    }

    /**
     * Sets `vo` to `null`, then frees the context. It waits for a call that runs on another thread, and wakes a
     * [waitForFrame] first. Freeing the context while `vo` is `libmpv` would make mpv drop the video track.
     */
    override fun close() {
        if (!closing.compareAndSet(expect = false, update = true)) return
        beforeClose?.dispose()
        // A core that is closing refuses the call; it drops its video output itself then.
        val _ = runCatching { mpv.setString("vo", "null") }
        gate.callIfOpen { MpvNative.renderWake(render) }
        gate.close()
        MpvNative.renderFree(render)
    }

    /** Opens render contexts. */
    public companion object {
        private const val UPDATE_FRAME = 1L

        /**
         * Creates a software render context on [mpv] and sets `vo` to `libmpv`, so a file that plays shows its
         * video here. Throws [IllegalStateException] when [mpv] is not initialised or is closed, and
         * [MpvException] when mpv refuses the context, for example while another one exists on the core.
         */
        public fun createSoftware(mpv: Mpv): MpvRenderContext {
            check(mpv.isInitialized) { "initialize() this Mpv before it renders" }
            val context = mpv.withNativeHandle { core ->
                val render = MpvNative.renderCreate(core)
                // A tagged Android address is negative too, but far below the Int range of mpv's error codes (#194).
                if (render in Int.MIN_VALUE.toLong()..-1L) {
                    throw MpvException(MpvError.of(render.toInt()), "mpv_render_context_create")
                }
                val context = MpvRenderContext(mpv, render)
                try {
                    context.beforeClose = mpv.onBeforeClose { context.close() }
                } catch (e: IllegalStateException) {
                    // The core began closing meanwhile: free the context while the core is still alive.
                    MpvNative.renderFree(render)
                    throw e
                }
                context
            }
            // The core starts with vo=null. libmpv can open only now that a render context exists.
            val switched = mpv.setString("vo", "libmpv")
            if (switched is MpvResult.Fail) {
                context.close()
                throw MpvException(switched.error, "vo=libmpv")
            }
            return context
        }

        private fun formatOf(layout: PixelLayout): String = when (layout) {
            PixelLayout.RgbaBytes -> "rgb0"
            PixelLayout.BgraBytes -> "bgr0"
            PixelLayout.ArgbBytes -> "0rgb"
            PixelLayout.AbgrBytes -> "0bgr"
            // 0xAARRGGBB in little-endian memory is the byte order blue, green, red, alpha.
            PixelLayout.ArgbInt -> "bgr0"
        }
    }
}
