package io.github.yuroyami.libmpv.canvas

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.use
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommand
import io.github.yuroyami.libmpv.getOrThrow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import org.jetbrains.skia.Bitmap

/** MpvCanvas in a Compose scene on the desktop JVM: the clip's colour fills the canvas, with black bars beside it. */
class MpvCanvasSceneTest {

    /** A limited frame has rounded sides, 34 by 26 here. The canvas has the shape of the video, so no bar may show. */
    @Test
    fun aLimitedFrameStillFillsACanvasOfTheSameShape() {
        val mpv = Mpv.create().apply {
            setOption("vo", "null").getOrThrow()
            setOption("ao", "null").getOrThrow()
            setOption("pause", "yes").getOrThrow()
            initialize().getOrThrow()
        }
        val renderer = MpvRenderer(mpv)
        try {
            renderer.maxFramePixels = 950
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour-fill.y4m", TestClip.bytes()))).getOrThrow()
            ImageComposeScene(width = 640, height = 480) { MpvCanvas(renderer, Modifier.fillMaxSize()) }.use { scene ->
                val deadline = System.nanoTime() + 20_000_000_000L
                while (System.nanoTime() < deadline) {
                    renderer.stats.value.failure?.let { fail("the renderer stopped: $it") }
                    val pixels = Bitmap.makeFromImage(scene.render())
                    if (TestClip.near(TestClip.ARGB, pixels.getColor(320, 240))) {
                        val stats = renderer.stats.value
                        assertEquals(34 to 26, stats.width to stats.height)
                        for ((x, y) in listOf(320 to 0, 320 to 479, 0 to 240, 639 to 240)) {
                            assertTrue(TestClip.near(TestClip.ARGB, pixels.getColor(x, y)), "a bar shows at $x, $y")
                        }
                        return
                    }
                    Thread.sleep(20)
                }
                fail("the canvas never showed the clip, stats ${renderer.stats.value}")
            }
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    @Test
    fun theCanvasShowsTheClipFittedInsideIt() {
        val mpv = Mpv.create().apply {
            setOption("vo", "null").getOrThrow()
            setOption("ao", "null").getOrThrow()
            setOption("pause", "yes").getOrThrow()
            initialize().getOrThrow()
        }
        val renderer = MpvRenderer(mpv)
        try {
            mpv.command(MpvCommand.of("loadfile", writeTestFile("colour.y4m", TestClip.bytes()))).getOrThrow()
            // The clip is 64 by 48, so a 256 by 96 canvas holds a 128 by 96 picture with a 64 pixel bar on each side.
            ImageComposeScene(width = 256, height = 96) { MpvCanvas(renderer, Modifier.fillMaxSize()) }.use { scene ->
                val deadline = System.nanoTime() + 20_000_000_000L
                var centre = 0
                while (System.nanoTime() < deadline) {
                    renderer.stats.value.failure?.let { fail("the renderer stopped: $it") }
                    val pixels = Bitmap.makeFromImage(scene.render())
                    centre = pixels.getColor(128, 48)
                    if (TestClip.near(TestClip.ARGB, centre)) {
                        assertEquals(0xFF000000.toInt(), pixels.getColor(10, 48), "the bar left of the picture is black")
                        assertEquals(0xFF000000.toInt(), pixels.getColor(245, 48), "the bar right of the picture is black")
                        assertTrue(TestClip.near(TestClip.ARGB, pixels.getColor(70, 10)), "the picture starts after the bar")
                        return
                    }
                    Thread.sleep(20)
                }
                fail("the canvas never showed the clip; the centre pixel is ${centre.toUInt().toString(16)}, stats ${renderer.stats.value}")
            }
        } finally {
            renderer.close()
            mpv.close()
        }
    }
}
