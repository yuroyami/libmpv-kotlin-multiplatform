package io.github.yuroyami.libmpv

import android.graphics.Bitmap
import io.github.yuroyami.kitecanvas.pixels.toAndroidBitmap

/**
 * The current frame as a bitmap, through `screenshot-raw`. [screenshotPixels] reads the frame, and
 * KiteCanvas copies it into the bitmap. No video, and a format with no 8-bit layout
 * ([ScreenshotRawFormat.Rgba64]), come back as [MpvResult.Fail].
 */
public fun Mpv.screenshot(mode: ScreenshotMode = ScreenshotMode.Subtitles, format: ScreenshotRawFormat = ScreenshotRawFormat.Rgba): MpvResult<Bitmap> =
    screenshotPixels(mode, format).map { it.toAndroidBitmap() }

/** A square [size] by [size] thumbnail of the current frame, cropped to the centre. What `MPVLib.grabThumbnail` did. */
public fun Mpv.thumbnail(size: Int): MpvResult<Bitmap> = screenshot(ScreenshotMode.Video).map { full ->
    val side = minOf(full.width, full.height)
    val square = Bitmap.createBitmap(full, (full.width - side) / 2, (full.height - side) / 2, side, side)
    Bitmap.createScaledBitmap(square, size, size, true)
}
