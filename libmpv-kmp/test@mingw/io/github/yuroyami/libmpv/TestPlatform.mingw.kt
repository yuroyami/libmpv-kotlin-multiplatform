package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.PixelBuffer

internal actual fun testDirectory(): String = checkNotNull(temporaryFolder())

/** Kotlin/Native on Windows has no image type to compare with. */
internal actual fun assertSameAsPlatformImage(mpv: Mpv, buffer: PixelBuffer) {}
