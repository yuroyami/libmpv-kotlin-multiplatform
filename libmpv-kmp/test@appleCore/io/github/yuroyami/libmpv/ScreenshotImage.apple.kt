package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.toPixelBuffer
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRelease
import kotlin.test.assertEquals

internal actual fun assertSameAsPlatformImage(mpv: Mpv, buffer: PixelBuffer) {
    val image = mpv.screenshot(ScreenshotMode.Video).getOrThrow()
    try {
        assertEquals(buffer.width.toULong(), CGImageGetWidth(image).toULong())
        assertEquals(buffer.height.toULong(), CGImageGetHeight(image).toULong())
        assertEquals(buffer.argbAt(32, 24), image.toPixelBuffer().argbAt(32, 24))
    } finally {
        CGImageRelease(image)
    }
}
