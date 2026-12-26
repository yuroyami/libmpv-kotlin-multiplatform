package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.PixelBuffer

internal actual fun testDirectory(): String = "/tmp/"

/** Kotlin/Native on Linux has no image type to compare with. */
internal actual fun assertSameAsPlatformImage(mpv: Mpv, buffer: PixelBuffer) {}
