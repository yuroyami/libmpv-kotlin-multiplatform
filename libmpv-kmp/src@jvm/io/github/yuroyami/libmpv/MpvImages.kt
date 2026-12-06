package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.toBufferedImage
import java.awt.image.BufferedImage

/**
 * The current frame as a `BufferedImage`, through `screenshot-raw`. [screenshotPixels] reads the frame, and
 * KiteCanvas copies it into the image. No video, and a format with no 8-bit layout
 * ([ScreenshotRawFormat.Rgba64]), come back as [MpvResult.Fail].
 */
public fun Mpv.screenshot(mode: ScreenshotMode = ScreenshotMode.Subtitles, format: ScreenshotRawFormat = ScreenshotRawFormat.Bgr0): MpvResult<BufferedImage> =
    screenshotPixels(mode, format).map { it.toBufferedImage() }
