package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** A real core takes a screenshot of a plain colour video, and the platform image has the same pixels. */
class ScreenshotTest {

    @Test
    fun aColourFrameComesBackAsAnOpaqueBuffer(): Unit = runBlocking {
        val mpv = createTestCore().apply {
            setOption("vo", "null").getOrThrow()
            setOption("ao", "null").getOrThrow()
            setOption("pause", "yes").getOrThrow()
            initialize().getOrThrow()
        }
        try {
            val seen = mutableListOf<MpvEvent>()
            withTimeoutOrNull(20_000) {
                mpv.events.onSubscription {
                    mpv.command(MpvCommand.of("loadfile", writeTestFile("colour.y4m", colourY4m()))).getOrThrow()
                }.first { seen += it; it is MpvEvent.PlaybackRestart || it is MpvEvent.EndFile }
            } ?: fail("timed out waiting for the first frame, events: $seen")
            if (seen.last() is MpvEvent.EndFile) fail("the file ended before a frame: $seen")
            val buffer = mpv.screenshotPixels(ScreenshotMode.Video).getOrThrow()
            assertEquals(64, buffer.width)
            assertEquals(48, buffer.height)
            assertEquals(AlphaKind.Opaque, buffer.alphaKind)
            assertNear(0xFF3366CC.toInt(), buffer.argbAt(32, 24))
            assertSameAsPlatformImage(mpv, buffer)
        } finally {
            mpv.close()
        }
    }

    /**
     * Three 64 by 48 frames of one colour as uncompressed YUV 4:4:4. The build has no lavfi, but FFmpeg reads Y4M.
     * Y 100, Cb 180, Cr 98 is 0x3366CC in limited-range BT.601.
     */
    private fun colourY4m(): ByteArray {
        val w = 64
        val h = 48
        val header = "YUV4MPEG2 W$w H$h F5:1 Ip A1:1 C444\n".encodeToByteArray()
        val frame = "FRAME\n".encodeToByteArray() +
            ByteArray(w * h) { 100 } + ByteArray(w * h) { 180.toByte() } + ByteArray(w * h) { 98 }
        return header + frame + frame + frame
    }

    private fun assertNear(expected: Int, actual: Int) {
        for (shift in intArrayOf(24, 16, 8, 0)) {
            val e = (expected ushr shift) and 0xFF
            val a = (actual ushr shift) and 0xFF
            // The colour goes through YUV and back, so each channel may move a few steps.
            assertTrue(kotlin.math.abs(e - a) <= 6, "pixel ${actual.toUInt().toString(16)}, expected about ${expected.toUInt().toString(16)}")
        }
    }
}

/** Takes the platform screenshot of the same frame and compares its centre pixel with [buffer]. */
internal expect fun assertSameAsPlatformImage(mpv: Mpv, buffer: PixelBuffer)
