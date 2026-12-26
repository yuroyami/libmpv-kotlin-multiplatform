package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.State
import kotlinx.coroutines.flow.StateFlow

/** One way of making frames for [MpvRenderer]: the GPU path on Android, or pixel frames of [PixelFrames]. */
internal interface RendererFrames : AutoCloseable {
    val frameNumber: State<Long>
    val stats: StateFlow<MpvRendererStats>
    var maxFramePixels: Int
    fun requestSize(width: Int, height: Int)
    /** Tells the renderer whether its canvas is on screen. Off screen, new frames are skipped and not rendered. */
    fun setVisible(visible: Boolean)
}
