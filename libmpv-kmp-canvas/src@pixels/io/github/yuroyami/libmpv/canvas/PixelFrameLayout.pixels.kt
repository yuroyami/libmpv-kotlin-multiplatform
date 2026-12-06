package io.github.yuroyami.libmpv.canvas

import io.github.yuroyami.kitecanvas.pixels.PixelLayout

/** Skia's native colour type on the JVM, macOS and iOS. */
internal actual val PIXEL_FRAME_LAYOUT: PixelLayout = PixelLayout.BgraBytes
