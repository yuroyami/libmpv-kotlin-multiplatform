package io.github.yuroyami.libmpv.canvas

import androidx.compose.ui.unit.IntSize
import kotlin.math.sqrt

/** The largest frame of the shape [width] by [height] that has at most [maxPixels] pixels. Never larger than asked. */
internal fun limitFrame(width: Int, height: Int, maxPixels: Int): IntSize {
    // Long, because the pixels of a size that Compose can ask for do not fit an Int.
    val pixels = width.toLong() * height
    if (pixels <= maxPixels) return IntSize(width, height)
    val scaledHeight = (height * sqrt(maxPixels.toDouble() / pixels)).toInt()
    // mpv takes the width from the height with this formula (aspect.c). Another rounding leaves a black column.
    val scaledWidth = (scaledHeight.toFloat() / height * width).toInt()
    // A side never reaches 0, so for a very long and thin frame the long side gives way.
    return when {
        scaledHeight < 1 -> IntSize(maxPixels, 1)
        scaledWidth < 1 -> IntSize(1, maxPixels)
        else -> IntSize(scaledWidth, scaledHeight)
    }
}

internal fun checkMaxFramePixels(value: Int): Unit = require(value > 0) { "maxFramePixels is $value, and a frame needs at least 1" }
