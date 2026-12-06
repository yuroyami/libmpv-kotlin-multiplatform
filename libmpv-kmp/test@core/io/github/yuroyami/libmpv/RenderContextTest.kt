package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.PixelLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.TimeSource

/** A real core draws a colour clip through the software render context, with no window and no GPU. */
class RenderContextTest {

    private fun start(vararg options: Pair<String, String>): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        options.forEach { (name, value) -> setOption(name, value).getOrThrow() }
        initialize().getOrThrow()
    }

    /** Renders new frames into [target] until the centre pixel has the clip's colour. Fails after [millis]. */
    private fun renderTheColour(context: MpvRenderContext, target: PixelBuffer, millis: Long = 20_000): PixelBuffer {
        val start = TimeSource.Monotonic.markNow()
        var last: PixelBuffer? = null
        while (start.elapsedNow().inWholeMilliseconds < millis) {
            if (!context.waitForFrame(timeoutMillis = 100)) continue
            val frame = context.render(target).getOrThrow()
            context.reportSwap()
            last = frame
            if (ColourClip.near(ColourClip.ARGB, frame.argbAt(frame.width / 2, frame.height / 2))) return frame
        }
        fail("no frame of the clip's colour after ${millis}ms; the last centre pixel was ${last?.argbAt(last.width / 2, last.height / 2)?.toUInt()?.toString(16)}")
    }

    @Test
    fun aFrameOfTheClipArrivesInEveryLayout() {
        val mpv = start("pause" to "yes")
        val context = MpvRenderContext.createSoftware(mpv)
        try {
            assertEquals("libmpv", mpv.getString("vo"))
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour.y4m", ColourClip.bytes()))).getOrThrow()
            val bgra = renderTheColour(context, PixelBuffer.ofBytes(ByteArray(64 * 48 * 4), 64, 48, PixelLayout.BgraBytes, AlphaKind.Premultiplied))
            assertEquals(AlphaKind.Opaque, bgra.alphaKind, "the fourth byte is undefined, so the frame is opaque")
            assertEquals(PixelLayout.BgraBytes, bgra.layout)
            // The other layouts take the same paused frame. mpv draws it again for a new target.
            for (layout in listOf(PixelLayout.RgbaBytes, PixelLayout.ArgbBytes, PixelLayout.AbgrBytes)) {
                val frame = context.render(PixelBuffer.ofBytes(ByteArray(64 * 48 * 4), 64, 48, layout, AlphaKind.Opaque)).getOrThrow()
                assertTrue(ColourClip.near(ColourClip.ARGB, frame.argbAt(32, 24)), "$layout gave ${frame.argbAt(32, 24).toUInt().toString(16)}")
            }
            val ints = context.render(PixelBuffer.ofInts(IntArray(64 * 48), 64, 48, AlphaKind.Opaque)).getOrThrow()
            assertTrue(ColourClip.near(ColourClip.ARGB, ints.argbAt(32, 24)), "ArgbInt gave ${ints.argbAt(32, 24).toUInt().toString(16)}")
        } finally {
            context.close()
            mpv.close()
        }
        assertTrue(context.isClosed)
    }

    /** A stride that is not the aligned one of the JNI copy, and an offset, still put every row in its place. */
    @Test
    fun aTargetWithAnOffsetAndAPaddedStrideGetsEveryRow() {
        val mpv = start("pause" to "yes")
        val context = MpvRenderContext.createSoftware(mpv)
        try {
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour-stride.y4m", ColourClip.bytes()))).getOrThrow()
            // 64 pixels need 256 bytes a row; 300 is not a multiple of 64, and the first 40 bytes stay the caller's.
            val bytes = ByteArray(40 + 300 * 48) { 7 }
            val frame = renderTheColour(context, PixelBuffer.ofBytes(bytes, 64, 48, PixelLayout.BgraBytes, AlphaKind.Opaque, offset = 40, rowStride = 300))
            for ((x, y) in listOf(0 to 0, 63 to 0, 0 to 47, 63 to 47, 32 to 24)) {
                assertTrue(ColourClip.near(ColourClip.ARGB, frame.argbAt(x, y)), "pixel $x,$y gave ${frame.argbAt(x, y).toUInt().toString(16)}")
            }
            assertTrue((0 until 40).all { bytes[it] == 7.toByte() }, "the bytes before the offset were written")
            val ints = IntArray(10 + 75 * 48) { 7 }
            val intFrame = context.render(PixelBuffer.ofInts(ints, 64, 48, AlphaKind.Opaque, offset = 10, rowStride = 75)).getOrThrow()
            for ((x, y) in listOf(0 to 0, 63 to 47)) {
                assertTrue(ColourClip.near(ColourClip.ARGB, intFrame.argbAt(x, y)), "int pixel $x,$y gave ${intFrame.argbAt(x, y).toUInt().toString(16)}")
            }
            assertTrue((0 until 10).all { ints[it] == 7 }, "the ints before the offset were written")
        } finally {
            context.close()
            mpv.close()
        }
    }

    /**
     * A target that is a view into a larger image leaves the parent's pixels outside the view untouched. The parent
     * row of 256 bytes is also the aligned row of a 56 pixel frame, so a copy of whole strides would reach outside.
     */
    @Test
    fun aViewIntoALargerImageWritesOnlyTheView() {
        val mpv = start("pause" to "yes")
        val context = MpvRenderContext.createSoftware(mpv)
        try {
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour-view.y4m", ColourClip.bytes()))).getOrThrow()
            // The parent is 64 by 60 pixels; the view is 56 by 42 from pixel 4,6. Every other byte holds a marker.
            // render() lets mpv write the rest of the stride after the last row, so those 8 pixels are left out.
            val parentWidth = 64
            val tail = 47 * parentWidth + 60 until 48 * parentWidth + 4
            fun outside(pixel: Int) = (pixel % parentWidth !in 4 until 60 || pixel / parentWidth !in 6 until 48) && pixel !in tail
            val bytes = ByteArray(parentWidth * 4 * 60) { 0x5A }
            val view = PixelBuffer.ofBytes(bytes, 56, 42, PixelLayout.BgraBytes, AlphaKind.Opaque, offset = (6 * parentWidth + 4) * 4, rowStride = parentWidth * 4)
            renderTheColour(context, view)
            val changed = bytes.indices.filter { outside(it / 4) && bytes[it] != 0x5A.toByte() }
            assertTrue(changed.isEmpty(), "${changed.size} bytes outside the view changed, the first at ${changed.firstOrNull()}")
            val ints = IntArray(parentWidth * 60) { 0x5A5A5A5A }
            val intView = PixelBuffer.ofInts(ints, 56, 42, AlphaKind.Opaque, offset = 6 * parentWidth + 4, rowStride = parentWidth)
            assertTrue(ColourClip.near(ColourClip.ARGB, context.render(intView).getOrThrow().argbAt(28, 21)))
            val changedInts = ints.indices.filter { outside(it) && ints[it] != 0x5A5A5A5A }
            assertTrue(changedInts.isEmpty(), "${changedInts.size} ints outside the view changed")
        } finally {
            context.close()
            mpv.close()
        }
    }

    @Test
    fun aTargetWithoutRoomOrAlignmentIsRefusedBeforeMpvSeesIt() {
        val mpv = start()
        MpvRenderContext.createSoftware(mpv).use { context ->
            // The array ends with the pixels of the last row, short of a full stride: mpv may write up to the stride.
            val short = PixelBuffer.ofBytes(ByteArray(320 + 64 * 4), 64, 2, PixelLayout.RgbaBytes, AlphaKind.Opaque, rowStride = 320)
            assertEquals(MpvError.INVALID_PARAMETER, (context.render(short) as MpvResult.Fail).error)
            val unaligned = PixelBuffer.ofBytes(ByteArray(64 * 4 + 2), 64, 1, PixelLayout.RgbaBytes, AlphaKind.Opaque, offset = 2)
            assertEquals(MpvError.INVALID_PARAMETER, (context.render(unaligned) as MpvResult.Fail).error)
        }
        mpv.close()
    }

    @Test
    fun aClosedContextIsRefusedAndAClosedCoreClosesItsContext() {
        val mpv = start()
        val context = MpvRenderContext.createSoftware(mpv)
        mpv.close()
        assertTrue(context.isClosed, "the core closes its render context first")
        assertFalse(context.waitForFrame(timeoutMillis = 10))
        assertFailsWith<IllegalStateException> { context.render(PixelBuffer.ofInts(IntArray(4), 2, 2, AlphaKind.Opaque)) }
        assertFailsWith<IllegalStateException> { MpvRenderContext.createSoftware(mpv) }
        assertFailsWith<IllegalStateException> { MpvRenderContext.createSoftware(createTestCore().also { it.close() }) }
    }

    /** Closing the context during playback leaves the video track, so a new context on the same core draws again. */
    @Test
    fun aNewContextOnTheSameCoreStillGetsVideo() {
        val mpv = start("loop-file" to "inf")
        try {
            val first = MpvRenderContext.createSoftware(mpv)
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour-loop.y4m", ColourClip.bytes(frames = 10, fps = 25)))).getOrThrow()
            renderTheColour(first, PixelBuffer.ofBytes(ByteArray(64 * 48 * 4), 64, 48, PixelLayout.BgraBytes, AlphaKind.Opaque))
            first.close()
            assertEquals("null", mpv.getString("vo"))
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the render context dropped the video track")
            MpvRenderContext.createSoftware(mpv).use { second ->
                renderTheColour(second, PixelBuffer.ofBytes(ByteArray(32 * 24 * 4), 32, 24, PixelLayout.RgbaBytes, AlphaKind.Opaque))
            }
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "the second context lost the video track")
        } finally {
            mpv.close()
        }
    }
}
