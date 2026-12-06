package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.toCGImage
import platform.CoreGraphics.CGImageRef

/**
 * The current frame as a `CGImage`, through `screenshot-raw`. [screenshotPixels] reads the frame, and
 * KiteCanvas copies it into the image. The caller owns the image and releases it with `CGImageRelease`.
 * No video, and a format with no 8-bit layout ([ScreenshotRawFormat.Rgba64]), come back as [MpvResult.Fail].
 */
public fun Mpv.screenshot(mode: ScreenshotMode = ScreenshotMode.Subtitles, format: ScreenshotRawFormat = ScreenshotRawFormat.Bgr0): MpvResult<CGImageRef> =
    screenshotPixels(mode, format).map { it.toCGImage() }
