package io.github.yuroyami.libmpv.canvas

import io.github.yuroyami.kitecanvas.pixels.compose.toPixelBuffer
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommand
import io.github.yuroyami.libmpv.getOrThrow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The images of the pixel renderer on the desktop JVM: a replaced image is closed, a draw never meets a closed one
 * (#193), and a canvas off screen costs no rendering (#131).
 */
@OptIn(ExperimentalAtomicApi::class)
class PixelImageLifetimeTest {

    private fun start(vararg options: Pair<String, String>): Mpv = Mpv.create().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        options.forEach { (name, value) -> setOption(name, value).getOrThrow() }
        initialize().getOrThrow()
    }

    private fun waitFor(renderer: MpvRenderer, what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            renderer.stats.value.failure?.let { fail("the renderer stopped: $it") }
            if (condition()) return
            Thread.sleep(5)
        }
        fail("$what did not happen in 20 s, stats ${renderer.stats.value}")
    }

    @Test
    fun replacedImagesAreClosedWhileAnotherThreadDraws() {
        val mpv = start("loop-file" to "inf")
        val renderer = MpvRenderer(mpv)
        val frames = renderer.frames
        val drawError = AtomicReference<Throwable>()
        val drawing = AtomicBoolean(true)
        val drawer = Thread {
            try {
                while (drawing.get()) renderer.drawFrame { frame -> frame.toPixelBuffer() }
            } catch (t: Throwable) {
                drawError.set(t)
            }
        }
        try {
            mpv.command(MpvCommand.of("loadfile", writeTestFile("size-change.y4m", TestClip.bytes(frames = 10, fps = 25)))).getOrThrow()
            drawer.start()
            waitFor(renderer, "the first frame") { renderer.stats.value.width == 64 }
            // The clip is 64 by 48. An aspect of 2:1 shows it as 96 by 48, and 1:1 as 64 by 64.
            repeat(50) { i ->
                val wide = i % 2 == 0
                mpv.setString("video-aspect-override", if (wide) "2:1" else "1:1").getOrThrow()
                waitFor(renderer, "frame size ${if (wide) "96x48" else "64x64"}") {
                    val stats = renderer.stats.value
                    if (wide) stats.width == 96 && stats.height == 48 else stats.width == 64 && stats.height == 64
                }
            }
            drawError.get()?.let { throw AssertionError("a draw failed", it) }
            val made = frames.imagesMade.load()
            assertTrue(made >= 51, "each size made an image, made $made")
            // The image on screen and the ones replaced in the last two draws stay open.
            assertTrue(frames.imagesClosed.load() >= made - 3, "replaced images are closed: made $made, closed ${frames.imagesClosed.load()}")
        } finally {
            drawing.set(false)
            drawer.join()
            renderer.close()
            mpv.close()
        }
        drawError.get()?.let { throw AssertionError("a draw failed", it) }
        assertEquals(frames.imagesMade.load(), frames.imagesClosed.load(), "close() closes every image")
    }

    @Test
    fun anOffScreenCanvasSkipsFramesAndRendersAgainOnScreen() {
        val mpv = start("loop-file" to "inf")
        val renderer = MpvRenderer(mpv)
        try {
            mpv.command(MpvCommand.of("loadfile", writeTestFile("visibility.y4m", TestClip.bytes(frames = 10, fps = 25)))).getOrThrow()
            waitFor(renderer, "five frames") { renderer.frameNumber.value >= 5 }
            renderer.setVisible(false)
            // A frame that the render thread had already started can still arrive.
            Thread.sleep(100)
            val hidden = renderer.frameNumber.value
            val skipped = renderer.stats.value.framesSkipped
            Thread.sleep(500)
            assertEquals(hidden, renderer.frameNumber.value, "no frame is rendered off screen")
            assertTrue(renderer.stats.value.framesSkipped > skipped, "frames are skipped off screen")
            renderer.setVisible(true)
            waitFor(renderer, "a frame back on screen") { renderer.frameNumber.value > hidden }
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    @Test
    fun aPausedVideoIsDrawnAgainWhenItComesBackOnScreen() {
        val mpv = start("pause" to "yes")
        val renderer = MpvRenderer(mpv)
        try {
            mpv.command(MpvCommand.of("loadfile", writeTestFile("paused.y4m", TestClip.bytes()))).getOrThrow()
            waitFor(renderer, "the first frame") { renderer.frameNumber.value >= 1 }
            Thread.sleep(200)
            val before = renderer.frameNumber.value
            renderer.setVisible(false)
            renderer.setVisible(true)
            waitFor(renderer, "a redraw of the paused frame") { renderer.frameNumber.value > before }
        } finally {
            renderer.close()
            mpv.close()
        }
    }
}
