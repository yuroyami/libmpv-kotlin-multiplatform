package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelLayout
import kotlin.test.Test
import kotlin.test.assertEquals

/** `screenshot-raw` bytes wrapped as a KiteCanvas pixel buffer. */
class ScreenshotBufferTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun bgr0WithRowPaddingIsOpaqueAndKeepsItsColours() {
        // Two pixels a row, a stride of 12, and an undefined X byte that must not become alpha.
        val data = bytes(
            0x11, 0x22, 0x33, 0x00, 0x44, 0x55, 0x66, 0x7F, 0, 0, 0, 0,
            0x77, 0x88, 0x99, 0x01, 0xAA, 0xBB, 0xCC, 0xFE, 0, 0, 0, 0,
        )
        val buffer = (screenshotBuffer(data, 2, 2, 12, "bgr0") as MpvResult.Ok).value
        assertEquals(PixelLayout.BgraBytes, buffer.layout)
        assertEquals(AlphaKind.Opaque, buffer.alphaKind)
        assertEquals(12, buffer.rowStride)
        assertEquals(0xFF332211.toInt(), buffer.argbAt(0, 0))
        assertEquals(0xFF665544.toInt(), buffer.argbAt(1, 0))
        assertEquals(0xFF998877.toInt(), buffer.argbAt(0, 1))
        assertEquals(0xFFCCBBAA.toInt(), buffer.argbAt(1, 1))
    }

    @Test
    fun rgbaAndBgraKeepTheirOrderAndAlpha() {
        val rgba = (screenshotBuffer(bytes(0x10, 0x20, 0x30, 0x40), 1, 1, 4, "rgba") as MpvResult.Ok).value
        assertEquals(PixelLayout.RgbaBytes, rgba.layout)
        assertEquals(AlphaKind.Premultiplied, rgba.alphaKind)
        val bgra = (screenshotBuffer(bytes(0x30, 0x20, 0x10, 0x40), 1, 1, 4, "bgra") as MpvResult.Ok).value
        assertEquals(PixelLayout.BgraBytes, bgra.layout)
        assertEquals(rgba.argbAt(0, 0), bgra.argbAt(0, 0))
    }

    @Test
    fun rgba64HasNoLayout() {
        assertEquals(MpvError.UNSUPPORTED, (screenshotBuffer(ByteArray(8), 1, 1, 8, "rgba64") as MpvResult.Fail).error)
    }

    @Test
    fun aNegativeStrideOrShortDataFails() {
        assertEquals(MpvError.PROPERTY_FORMAT, (screenshotBuffer(ByteArray(8), 1, 2, -4, "bgra") as MpvResult.Fail).error)
        assertEquals(MpvError.PROPERTY_FORMAT, (screenshotBuffer(ByteArray(4), 2, 1, 8, "rgba") as MpvResult.Fail).error)
    }
}
