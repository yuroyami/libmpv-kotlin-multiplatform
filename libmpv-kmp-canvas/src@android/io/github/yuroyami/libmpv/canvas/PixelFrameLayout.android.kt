package io.github.yuroyami.libmpv.canvas

import io.github.yuroyami.kitecanvas.pixels.PixelLayout

/** An Android ARGB_8888 bitmap holds its bytes in RGBA order. mpv renders it as rgb0. */
internal actual val PIXEL_FRAME_LAYOUT: PixelLayout = PixelLayout.RgbaBytes
