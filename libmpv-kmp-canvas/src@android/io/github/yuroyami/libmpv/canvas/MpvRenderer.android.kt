package io.github.yuroyami.libmpv.canvas

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.ImageBitmap
import io.github.yuroyami.kitecanvas.surface.compose.ReleaseGpuImageFrames
import io.github.yuroyami.libmpv.Mpv
import kotlinx.coroutines.flow.StateFlow

/**
 * The GPU renderer: OpenGL ES into the buffers of a KiteCanvas `GpuImage`, which Compose draws as bitmaps. When that path cannot start, because
 * EGL or the hardware buffers fail, the renderer draws pixel frames of mpv's software renderer instead, and
 * [MpvRendererStats.readback] is true.
 */
public actual class MpvRenderer internal constructor(
    public actual val mpv: Mpv,
    /** Starts the GPU path. Tests pass one that fails, to reach the fallback. */
    startGpu: (Mpv) -> RendererFrames,
) : AutoCloseable {

    public actual constructor(mpv: Mpv) : this(mpv, ::GpuFrames)

    internal val frames: RendererFrames = try {
        startGpu(mpv)
    } catch (e: MpvRendererException) {
        Log.w("libmpv-kmp", "the GPU renderer cannot start (${e.message}); drawing pixel frames instead")
        PixelFrames(mpv)
    }

    public actual val frameNumber: State<Long> get() = frames.frameNumber
    public actual val stats: StateFlow<MpvRendererStats> get() = frames.stats
    public actual fun requestSize(width: Int, height: Int): Unit = frames.requestSize(width, height)
    public actual fun currentFrame(): ImageBitmap? = frames.currentFrame()
    internal actual fun drawFrame(draw: (ImageBitmap) -> Unit): Unit = frames.drawFrame(draw)
    internal actual fun setVisible(visible: Boolean): Unit = frames.setVisible(visible)
    actual override fun close(): Unit = frames.close()
}

@Composable
internal actual fun ReleaseRendererFrames(renderer: MpvRenderer) {
    val gpu = renderer.frames as? GpuFrames ?: return
    ReleaseGpuImageFrames(gpu.gpuImage)
}
