package io.github.yuroyami.libmpv.canvas

import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kitecanvas.pixels.compose.toPixelBuffer
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommand
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.getOrNull
import io.github.yuroyami.libmpv.getOrThrow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** The pixel renderer with no Compose scene: a real core plays a colour clip, and the renderer's image shows it. */
class PixelRendererTest {

    private fun start(vararg options: Pair<String, String>): Mpv = Mpv.create().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        options.forEach { (name, value) -> setOption(name, value).getOrThrow() }
        initialize().getOrThrow()
    }

    private fun frame(renderer: MpvRenderer): PixelBuffer? = renderer.frames.image.withFrame { image, _ -> image.toPixelBuffer() }

    /** Waits until the renderer has published [frames] frames more than [after], and answers the centre pixel. */
    private suspend fun centreAfterFrames(renderer: MpvRenderer, frames: Long = 1, after: Long = 0): Int {
        val start = TimeSource.Monotonic.markNow()
        while (start.elapsedNow().inWholeSeconds < 20) {
            renderer.stats.value.failure?.let { fail("the renderer stopped: $it") }
            if (renderer.frameNumber.value >= after + frames) {
                val frame = assertNotNull(frame(renderer), "a published frame has an image")
                return frame.argbAt(frame.width / 2, frame.height / 2)
            }
            delay(20)
        }
        fail("no frame after 20 s, stats ${renderer.stats.value}")
    }

    @Test
    fun aFrameOfTheClipArrivesAtTheVideoSize(): Unit = runBlocking {
        val mpv = start("pause" to "yes")
        val renderer = MpvRenderer(mpv)
        try {
            assertEquals(null, frame(renderer), "no frame before the first one")
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour.y4m", TestClip.bytes()))).getOrThrow()
            var centre = centreAfterFrames(renderer)
            // A frame before the video is ready can be black, so wait for the colour.
            while (!TestClip.near(TestClip.ARGB, centre)) centre = centreAfterFrames(renderer, after = renderer.frameNumber.value)
            val stats = renderer.stats.value
            assertEquals(64, stats.width)
            assertEquals(48, stats.height)
            assertTrue(stats.readback)
            renderer.requestSize(1000, 10)
            assertEquals(64, assertNotNull(frame(renderer)).width, "frames keep the video size")
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** A new limit draws the current frame again while paused, smaller and in the same shape, and taking it away undoes that. */
    @Test
    fun aPixelLimitMakesTheFramesSmaller(): Unit = runBlocking {
        val mpv = start("pause" to "yes")
        val renderer = MpvRenderer(mpv)
        try {
            assertFailsWith<IllegalArgumentException> { renderer.maxFramePixels = 0 }
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour-limit.y4m", TestClip.bytes()))).getOrThrow()
            while (!TestClip.near(TestClip.ARGB, centreAfterFrames(renderer, after = 0))) delay(20)
            renderer.maxFramePixels = 32 * 24
            awaitWidth(renderer, 32)
            assertEquals(24, renderer.stats.value.height)
            val small = assertNotNull(frame(renderer))
            assertEquals(32 to 24, small.width to small.height)
            assertTrue(TestClip.near(TestClip.ARGB, small.argbAt(16, 12)), "the smaller frame shows the clip")
            renderer.maxFramePixels = Int.MAX_VALUE
            awaitWidth(renderer, 64)
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    private suspend fun awaitWidth(renderer: MpvRenderer, width: Int) {
        val start = TimeSource.Monotonic.markNow()
        while (renderer.stats.value.width != width) {
            if (start.elapsedNow().inWholeSeconds >= 20) fail("no frame of width $width, stats ${renderer.stats.value}")
            delay(20)
        }
    }

    @Test
    fun aClosedCoreIsRefusedAndClosingTheCoreStopsTheRenderer() {
        val closed = Mpv.create().also { it.close() }
        assertFailsWith<IllegalStateException> { MpvRenderer(closed) }
        val mpv = start()
        val renderer = MpvRenderer(mpv)
        mpv.close()
        renderer.close()
        assertEquals(null, renderer.stats.value.failure)
    }

    /** A renderer closed during playback leaves the video track, so a new renderer on the same core draws again. */
    @Test
    fun aNewRendererOnTheSameCoreStillGetsVideo(): Unit = runBlocking {
        val mpv = start("loop-file" to "inf")
        try {
            val first = MpvRenderer(mpv)
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour-loop.y4m", TestClip.bytes(frames = 10, fps = 25)))).getOrThrow()
            centreAfterFrames(first, frames = 5)
            first.close()
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the renderer dropped the video track")
            val second = MpvRenderer(mpv)
            try {
                assertTrue(TestClip.near(TestClip.ARGB, centreAfterFrames(second, frames = 5)), "the second renderer shows the clip")
            } finally {
                second.close()
            }
        } finally {
            mpv.close()
        }
    }
}
