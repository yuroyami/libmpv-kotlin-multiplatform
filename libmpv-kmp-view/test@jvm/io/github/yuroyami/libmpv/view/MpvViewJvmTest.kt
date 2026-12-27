package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.AwtGlClient
import io.github.yuroyami.kitecanvas.surface.SurfaceSize
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.getOrNull
import java.awt.Canvas
import java.awt.EventQueue
import java.awt.Frame
import java.awt.Graphics
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MpvViewJvmTest {
    /** A canvas that draws into an image, so the test can read the picture without a screen. */
    private class ImageCanvas : Canvas() {
        val image = BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB)
        init { setSize(image.width, image.height) }
        override fun getGraphics(): Graphics = image.createGraphics()
        fun centre(): Int = image.getRGB(image.width / 2, image.height / 2)
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 20_000_000_000
        while (!condition()) {
            assertTrue(System.nanoTime() < end, "waited 20 s for $what")
            Thread.sleep(20)
        }
    }

    private fun <T> onEdt(block: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    @Test
    fun theClipShowsWithBarsAndComesBackOnANewSurface() {
        playingCore().use { mpv ->
            val client = MpvPixelClient(mpv)
            val size = SurfaceSize(200, 100)
            val first = ImageCanvas()
            client.onSurfaceReady(first, size)
            waitUntil("the colour of the clip") { TestClip.near(TestClip.ARGB, first.centre()) }
            assertEquals(0xFF000000.toInt(), first.image.getRGB(2, 50), "the clip is 4:3, so the sides are bars")
            client.onSurfaceGone(first)
            waitUntil("frames to be skipped") { client.stats.value.framesSkipped > 3 }
            val second = ImageCanvas()
            client.onSurfaceReady(second, size)
            waitUntil("the colour on the new surface") { TestClip.near(TestClip.ARGB, second.centre()) }
            assertEquals(null, client.stats.value.failure)
            client.close()
            client.close()
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the view dropped the video track")
        }
    }

    @Test
    fun closingTheCoreStopsTheClient() {
        val mpv = playingCore()
        val client = MpvPixelClient(mpv)
        mpv.close()
        assertEquals(null, client.stats.value.failure)
        client.close()
        assertFailsWith<IllegalStateException> { MpvPixelClient(mpv) }
        Mpv.create().use { assertFailsWith<IllegalStateException>("not initialised") { MpvPixelClient(it) } }
    }

    @Test
    fun theViewShowsPixelFramesInAWindowAndAfterItComesBack(): Unit = showInAWindow(MpvViewRenderer.Pixels)

    @Test
    fun theViewShowsOpenGlFramesInAWindowAndAfterItComesBack() {
        if (GraphicsEnvironment.isHeadless() || !AwtGlClient.isSupported()) {
            assertFalse(openGlRequired, "no OpenGL host")
            return println("skipped: no OpenGL host")
        }
        showInAWindow(MpvViewRenderer.OpenGl)
    }

    /** A virtual machine, such as the macOS runner of CI, can have no OpenGL. The view must then have fallen back for that reason alone. */
    private fun rendererHere(wanted: MpvViewRenderer, stats: MpvViewStats): MpvViewRenderer {
        val noContext = wanted == MpvViewRenderer.OpenGl && stats.fallbackReason?.contains("this system has no OpenGL context") == true
        if (noContext) assertFalse(openGlRequired, stats.fallbackReason.orEmpty())
        if (noContext) println("this machine has no OpenGL, so the view shows pixel frames: ${stats.fallbackReason}")
        return if (noContext) MpvViewRenderer.Pixels else wanted
    }

    /** CI sets this where a software driver draws OpenGL, so a missing context fails the test there. */
    private val openGlRequired = System.getenv("LIBMPV_KMP_REQUIRE_OPENGL") == "true"

    /** CI sets this where the test may read the screen. macOS asks the user for a permission first. */
    private val screenReadable = System.getenv("LIBMPV_KMP_READ_SCREEN") == "true"

    /** Waits until the centre of [view] on the screen has the colour of the clip. */
    private fun waitForTheClipOnTheScreen(view: MpvView) {
        if (!screenReadable) return
        val robot = Robot()
        waitUntil("the colour of the clip on the screen") {
            val centre = onEdt { view.locationOnScreen.apply { translate(view.width / 2, view.height / 2) } }
            TestClip.near(TestClip.ARGB, robot.createScreenCapture(Rectangle(centre.x, centre.y, 1, 1)).getRGB(0, 0))
        }
    }

    private fun showInAWindow(renderer: MpvViewRenderer) {
        if (GraphicsEnvironment.isHeadless()) {
            assertFalse(openGlRequired || screenReadable, "no display")
            return println("skipped: no display")
        }
        playingCore().use { mpv ->
            val view = onEdt { MpvView(mpv, renderer = renderer) }
            val window = onEdt {
                Frame("MpvViewJvmTest").apply {
                    focusableWindowState = false
                    isUndecorated = true
                    add(view)
                    setSize(64, 48)
                    isVisible = true
                }
            }
            try {
                waitUntil("three frames") { view.stats.value.framesShown >= 3 }
                waitForTheClipOnTheScreen(view)
                onEdt { window.remove(view) }
                val before = view.stats.value.framesShown
                onEdt { window.add(view); window.validate() }
                waitUntil("frames after the view came back") { view.stats.value.framesShown > before + 3 }
                waitForTheClipOnTheScreen(view)
                assertEquals(null, view.stats.value.failure)
                assertEquals(rendererHere(renderer, view.stats.value), view.stats.value.renderer, "fell back: ${view.stats.value.fallbackReason}")
            } finally {
                onEdt { window.dispose(); view.close() }
            }
        }
    }
}
