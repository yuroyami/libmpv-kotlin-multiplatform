package io.github.yuroyami.libmpv.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.unit.IntSize
import io.github.yuroyami.kitecanvas.pixels.compose.LiveImage
import io.github.yuroyami.libmpv.Mpv
import kotlin.math.max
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
    val painter = rememberMpvPainter(renderer, filterQuality)
    // Off screen, or at a size of 0, the renderer skips frames instead of rendering them.
    val tracked = modifier
        .onVisibilityChanged { renderer.setVisible(it) }
        .onSizeChanged { renderer.requestSize(it.width, it.height) }
    // A layer of its own, so each new frame re-records this drawing only, not everything that shares the parent's layer.
    Canvas(tracked.graphicsLayer()) {
        // Before the first frame, the canvas stays clear. The painter draws again for each frame by itself.
        if (renderer.frameNumber.value > 0) drawFitted(painter)
    }
}

// Fit inside and centre. A frame at the canvas size, as on Android, fills the canvas.
private fun DrawScope.drawFitted(painter: Painter) {
    val frame = painter.intrinsicSize
    if (frame.isUnspecified) return
    val scale = min(size.width / frame.width, size.height / frame.height)
    // MpvRenderer.maxFramePixels rounds each side down. A gap below one frame pixel is that rounding, not another shape.
    val fills = max(size.width / scale - frame.width, size.height / scale - frame.height) < 1f
    val width = (if (fills) size.width else frame.width * scale).roundToInt()
    val height = (if (fills) size.height else frame.height * scale).roundToInt()
    if (width < size.width.roundToInt() || height < size.height.roundToInt()) drawRect(Color.Black)
    val left = ((size.width - width) / 2).roundToInt().toFloat()
    val top = ((size.height - height) / 2).roundToInt().toFloat()
    translate(left, top) { with(painter) { draw(Size(width.toFloat(), height.toFloat())) } }
}

/**
 * A painter that draws the newest frame of [renderer], and draws again for each new one. [MpvCanvas] uses it. Take it
 * for an `Image` or a draw of your own, and call [MpvRenderer.requestSize] with the size that you draw at.
 *
 * Its intrinsic size is the size of the newest frame. Use one painter for each renderer.
 */
@Composable
public expect fun rememberMpvPainter(renderer: MpvRenderer, filterQuality: FilterQuality = FilterQuality.Low): Painter

@Composable
internal fun rememberPixelPainter(frames: PixelFrames, filterQuality: FilterQuality): Painter =
    remember(frames, filterQuality) { PixelPainter(frames.image, filterQuality) }

// LiveImage has a painter of its own, but that one takes no filter quality.
private class PixelPainter(private val image: LiveImage, private val filterQuality: FilterQuality) : Painter() {
    override val intrinsicSize: Size get() = image.painter.intrinsicSize

    override fun DrawScope.onDraw() {
        image.draw(this) { frame, _ ->
            drawImage(frame, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = filterQuality)
        }
    }
}
