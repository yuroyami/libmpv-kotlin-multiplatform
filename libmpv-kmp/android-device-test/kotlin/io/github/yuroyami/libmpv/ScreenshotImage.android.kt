package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import kotlin.test.assertEquals

internal actual fun assertSameAsPlatformImage(mpv: Mpv, buffer: PixelBuffer) {
    val image = mpv.screenshot(ScreenshotMode.Video).getOrThrow()
    assertEquals(buffer.width, image.width)
    assertEquals(buffer.height, image.height)
    assertEquals(buffer.argbAt(32, 24), image.getPixel(32, 24))
}
