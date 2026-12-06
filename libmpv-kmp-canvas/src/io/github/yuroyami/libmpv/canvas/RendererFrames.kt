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
}
