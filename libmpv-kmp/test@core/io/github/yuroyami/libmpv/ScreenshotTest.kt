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
                    mpv.command(MpvCommand.of("loadfile", writeTestFile("colour.y4m", ColourClip.bytes()))).getOrThrow()
                }.first { seen += it; it is MpvEvent.PlaybackRestart || it is MpvEvent.EndFile }
            } ?: fail("timed out waiting for the first frame, events: $seen")
            if (seen.last() is MpvEvent.EndFile) fail("the file ended before a frame: $seen")
            val buffer = mpv.screenshotPixels(ScreenshotMode.Video).getOrThrow()
            assertEquals(64, buffer.width)
            assertEquals(48, buffer.height)
            assertEquals(AlphaKind.Opaque, buffer.alphaKind)
            assertNear(ColourClip.ARGB, buffer.argbAt(32, 24))
            assertSameAsPlatformImage(mpv, buffer)
        } finally {
            mpv.close()
        }
    }

    private fun assertNear(expected: Int, actual: Int) {
        assertTrue(ColourClip.near(expected, actual), "pixel ${actual.toUInt().toString(16)}, expected about ${expected.toUInt().toString(16)}")
    }
}

/** Takes the platform screenshot of the same frame and compares its centre pixel with [buffer]. */
internal expect fun assertSameAsPlatformImage(mpv: Mpv, buffer: PixelBuffer)
