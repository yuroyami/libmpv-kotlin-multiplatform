package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.State
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.StateFlow

/** One way of making frames for [MpvRenderer]: the GPU path on Android, or pixel frames of [PixelFrames]. */
internal interface RendererFrames : AutoCloseable {
    val frameNumber: State<Long>
    val stats: StateFlow<MpvRendererStats>
    fun requestSize(width: Int, height: Int)
    fun currentFrame(): ImageBitmap?

    /** Draws the newest frame with [draw], which runs before the frame can be freed. Nothing happens before the first one. */
    fun drawFrame(draw: (ImageBitmap) -> Unit) {
        currentFrame()?.let(draw)
    }

    /** Tells the renderer whether its canvas is on screen. Off screen, new frames are skipped and not rendered. */
    fun setVisible(visible: Boolean)
}
