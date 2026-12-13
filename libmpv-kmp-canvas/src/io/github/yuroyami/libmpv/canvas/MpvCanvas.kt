package io.github.yuroyami.libmpv.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.yuroyami.libmpv.Mpv
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One renderer for the life of the composition. Start the [mpv] without a window context, as
 * `MpvOptions.forCanvas()` does on Android; the renderer switches `vo` to `libmpv` once its render context exists.
 * The renderer closes when the composition forgets it, and also when Compose abandons the composition before it
 * commits.
 */
@Composable
public fun rememberMpvRenderer(mpv: Mpv): MpvRenderer = remember(mpv) { RememberedRenderer(MpvRenderer(mpv)) }.renderer

/** A DisposableEffect never runs for an abandoned composition; a RememberObserver hears about it (#91). */
private class RememberedRenderer(val renderer: MpvRenderer) : RememberObserver {
    override fun onRemembered() = Unit
    override fun onForgotten() = renderer.close()
    override fun onAbandoned() = renderer.close()
}

/**
 * mpv's output as a plain drawn image. Anything Compose can do to a drawing, it can do to this:
 * blur it, animate it, clip it, put it in a graphics layer, capture it. Draw each [renderer] in one
 * `MpvCanvas` only: two would free each other's frames.
 *
 * On Android, frames are rendered at the canvas size through the GPU, and mpv fits the video inside them.
 * It costs one extra GPU pass over a `SurfaceView`, and a CPU copy per frame on API 26 to 30.
 * On the desktop JVM, macOS and iOS, mpv's software renderer draws each frame at the size of the video,
 * and the canvas scales it to fit, with black bars where the aspect ratio differs. That path is slow:
 * see `docs/compose-canvas.md` for the measured numbers and for when a surface is the better choice.
 * mpv's `keepaspect`, `panscan` and `video-zoom` properties decide the fit inside each frame.
 */
@Composable
public fun MpvCanvas(
    renderer: MpvRenderer,
    modifier: Modifier = Modifier,
    filterQuality: FilterQuality = FilterQuality.Low,
) {
    ReleaseRendererFrames(renderer)
    // Off screen, or at a size of 0, the renderer skips frames instead of rendering them.
    val tracked = modifier
        .onVisibilityChanged { renderer.setVisible(it) }
        .onSizeChanged { renderer.requestSize(it.width, it.height) }
    // A layer of its own, so each new frame re-records this drawing only, not everything that shares the parent's layer.
    Canvas(tracked.graphicsLayer()) {
        renderer.frameNumber.value // read so this draw runs once per published frame
        renderer.drawFrame { frame -> drawFitted(frame, filterQuality) }
    }
}

// Fit inside and centre. A frame at the canvas size, as on Android, fills the canvas.
private fun DrawScope.drawFitted(frame: ImageBitmap, filterQuality: FilterQuality) {
    val scale = min(size.width / frame.width, size.height / frame.height)
    val width = (frame.width * scale).roundToInt()
    val height = (frame.height * scale).roundToInt()
    if (width < size.width.roundToInt() || height < size.height.roundToInt()) drawRect(Color.Black)
    drawImage(
        frame,
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width, height),
        filterQuality = filterQuality,
    )
}

/** Frees the GPU buffers of [renderer] once the UI renderer has finished the draws that showed them. Android only. */
@Composable
internal expect fun ReleaseRendererFrames(renderer: MpvRenderer)
