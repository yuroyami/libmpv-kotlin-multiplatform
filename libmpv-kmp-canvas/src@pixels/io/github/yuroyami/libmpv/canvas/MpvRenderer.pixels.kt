package io.github.yuroyami.libmpv.canvas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.Painter
import io.github.yuroyami.libmpv.Mpv
import kotlinx.coroutines.flow.StateFlow

/** The pixel renderer: mpv's software renderer at the video size, into a KiteCanvas `LiveImage`. */
public actual class MpvRenderer actual constructor(public actual val mpv: Mpv) : AutoCloseable {
    internal val frames: PixelFrames = PixelFrames(mpv)
    public actual val frameNumber: State<Long> get() = frames.frameNumber
    public actual val stats: StateFlow<MpvRendererStats> get() = frames.stats
    public actual var maxFramePixels: Int by frames::maxFramePixels
    public actual fun requestSize(width: Int, height: Int): Unit = frames.requestSize(width, height)
    internal actual fun setVisible(visible: Boolean): Unit = frames.setVisible(visible)
    actual override fun close(): Unit = frames.close()
}

@Composable
public actual fun rememberMpvPainter(renderer: MpvRenderer, filterQuality: FilterQuality): Painter =
    rememberPixelPainter(renderer.frames, filterQuality)
