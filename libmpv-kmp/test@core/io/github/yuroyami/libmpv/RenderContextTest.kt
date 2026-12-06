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
