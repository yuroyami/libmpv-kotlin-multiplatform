package io.github.yuroyami.libmpv.compose

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.unit.dp
import io.github.yuroyami.kitecanvas.surface.compose.hasGlSurface
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.getOrThrow
import io.github.yuroyami.libmpv.view.MpvViewRenderer
import io.github.yuroyami.libmpv.view.MpvViewStats
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import javax.swing.JFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** MpvSurface in a real Compose window. It skips where there is no display. */
class MpvSurfaceJvmTest {
    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 20_000_000_000
        while (!condition()) {
            assertTrue(System.nanoTime() < end, "waited 20 s for $what")
            Thread.sleep(20)
        }
    }

    /** Endless colour bars, which need no file. */
    private fun configure(mpv: Mpv) {
        mpv.setOption("ao", "null").getOrThrow()
        mpv.setOption("idle", "yes").getOrThrow()
        mpv.setOption("force-window", "no").getOrThrow()
        mpv.setOption("loop-file", "inf").getOrThrow()
    }

    /** One grey frame in a Y4M clip, as a hex URL. */
    private fun clip(): String {
        val header = "YUV4MPEG2 W16 H16 F25:1 Ip A1:1 C420jpeg\n"
        val bytes = buildList {
            addAll(header.encodeToByteArray().toList())
            repeat(25) {
                addAll("FRAME\n".encodeToByteArray().toList())
                addAll(List(16 * 16 * 3 / 2) { 0x80.toByte() })
            }
        }.toByteArray()
        return "hex://" + bytes.toHexString()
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

    private fun attachesAndDetaches(useGl: Boolean, renderer: MpvViewRenderer) {
        if (GraphicsEnvironment.isHeadless()) {
            assertFalse(openGlRequired, "no display")
            return println("skipped: no display")
        }
        var composed by mutableStateOf(true)
        var shown by mutableStateOf(true)
        var stats: (() -> MpvViewStats)? = null
        var core: Mpv? = null
        lateinit var frame: JFrame
        EventQueue.invokeAndWait {
            frame = JFrame("MpvSurfaceJvmTest").apply {
                focusableWindowState = false
                contentPane.add(ComposePanel().apply {
                    setContent {
                        if (composed) {
                            val mpv = rememberMpv(::configure)
                            core = mpv
                            if (shown) MpvSurface(mpv, Modifier.size(64.dp, 48.dp), null, useGl) { stats = it }
                        }
                    }
                })
                setSize(200, 150)
                isVisible = true
            }
        }
        try {
            waitUntil("the core") { core != null }
            val mpv = core!!
            mpv.command(MpvCommands.loadFile(clip())).getOrThrow()
            repeat(3) {
                waitUntil("frames of surface $it, ${stats?.invoke()}") { (stats?.invoke()?.framesShown ?: 0) > 3 }
                assertEquals(null, stats!!().failure)
                assertEquals(rendererHere(renderer, stats!!()), stats!!().renderer, "fell back: ${stats!!().fallbackReason}")
                val last = stats!!
                EventQueue.invokeAndWait { shown = false }
                Thread.sleep(200)
                val after = last().framesShown
                Thread.sleep(200)
                assertEquals(after, last().framesShown, "the surface draws after it left")
                assertNotNull(mpv.getString("vid"), "the core lost its video track")
                stats = null
                EventQueue.invokeAndWait { shown = true }
            }
            EventQueue.invokeAndWait { composed = false }
            waitUntil("the core to close") { mpv.isClosed }
        } finally {
            EventQueue.invokeAndWait { frame.dispose() }
        }
    }

    @Test
    fun openGlAttachesAndDetachesWithTheComposable() {
        if (!GraphicsEnvironment.isHeadless() && !hasGlSurface) {
            assertFalse(openGlRequired, "no OpenGL host")
            return println("skipped: no OpenGL host")
        }
        attachesAndDetaches(useGl = true, MpvViewRenderer.OpenGl)
    }

    @Test
    fun pixelFramesAttachAndDetachWithTheComposable(): Unit = attachesAndDetaches(useGl = false, MpvViewRenderer.Pixels)
}
