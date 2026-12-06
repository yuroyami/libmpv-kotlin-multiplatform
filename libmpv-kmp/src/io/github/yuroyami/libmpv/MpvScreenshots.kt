package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.PixelLayout

/**
 * The current frame as a KiteCanvas [PixelBuffer], through `screenshot-raw`. The buffer wraps the bytes
 * that mpv returned and keeps mpv's row stride, so nothing is copied.
 *
 * - [ScreenshotRawFormat.Bgr0] gives [PixelLayout.BgraBytes] with [AlphaKind.Opaque].
 * - [ScreenshotRawFormat.Bgra] gives [PixelLayout.BgraBytes], and [ScreenshotRawFormat.Rgba] gives
 *   [PixelLayout.RgbaBytes], both with [AlphaKind.Premultiplied].
 *
 * No video, a [ScreenshotRawFormat.Rgba64] image and a negative stride come back as [MpvResult.Fail].
 */
public fun Mpv.screenshotPixels(
    mode: ScreenshotMode = ScreenshotMode.Subtitles,
    format: ScreenshotRawFormat = ScreenshotRawFormat.Bgr0,
): MpvResult<PixelBuffer> {
    val node = when (val r = command(MpvCommands.screenshotRaw(mode, format))) {
        is MpvResult.Fail -> return r
        is MpvResult.Ok -> r.value
    }
    val m = node.asMap()
    val w = m?.get("w")?.asLong()?.toInt()
    val h = m?.get("h")?.asLong()?.toInt()
    val stride = m?.get("stride")?.asLong()?.toInt()
    val data = m?.get("data")?.asBytes()
    val pixelFormat = m?.get("format")?.asString()
    if (w == null || h == null || stride == null || data == null || pixelFormat == null) {
        return MpvResult.Fail(MpvError.PROPERTY_FORMAT, "screenshot-raw answered $node")
    }
    return screenshotBuffer(data, w, h, stride, pixelFormat)
}

/** Wraps a `screenshot-raw` image. Internal so the common tests can call it with synthetic data. */
internal fun screenshotBuffer(data: ByteArray, width: Int, height: Int, stride: Int, format: String): MpvResult<PixelBuffer> {
    val (layout, alpha) = when (format) {
        "bgr0" -> PixelLayout.BgraBytes to AlphaKind.Opaque
        "bgra" -> PixelLayout.BgraBytes to AlphaKind.Premultiplied
        "rgba" -> PixelLayout.RgbaBytes to AlphaKind.Premultiplied
        else -> return MpvResult.Fail(MpvError.UNSUPPORTED, "screenshot-raw format $format has no 8-bit pixel layout")
    }
    if (width <= 0 || height <= 0 || stride < width * 4) {
        return MpvResult.Fail(MpvError.PROPERTY_FORMAT, "screenshot-raw answered ${width}x$height with stride $stride")
    }
    return try {
        MpvResult.Ok(PixelBuffer.ofBytes(data, width, height, layout, alpha, rowStride = stride))
    } catch (e: IllegalArgumentException) {
        MpvResult.Fail(MpvError.PROPERTY_FORMAT, "screenshot-raw data does not fit ${width}x$height: ${e.message}")
    }
}
