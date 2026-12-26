package io.github.yuroyami.libmpv.compose

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.getOrThrow
import io.github.yuroyami.libmpv.view.MpvViewRenderer
import io.github.yuroyami.libmpv.view.MpvViewStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.UIKit.UIWindow

/** MpvSurface in a UIKit window. These tests need an iOS simulator. */
@OptIn(ExperimentalForeignApi::class)
class MpvSurfaceIosTest {
    private fun waitUntil(what: String, condition: () -> Boolean) {
        val start = TimeSource.Monotonic.markNow()
        while (!condition()) {
            // The simulator of a CI runner needs many seconds for its first GL context.
            assertTrue(start.elapsedNow().inWholeSeconds < 120, "waited 120 s for $what")
            NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.05))
        }
    }

    /** One second of grey video as a hex URL. */
    @OptIn(ExperimentalStdlibApi::class)
    private fun clip(): String {
        val frame = "FRAME\n".encodeToByteArray() + ByteArray(16 * 16 * 3 / 2) { 0x80.toByte() }
        return "hex://" + "YUV4MPEG2 W16 H16 F25:1 Ip A1:1 C420jpeg\n".encodeToByteArray().toHexString() + frame.toHexString().repeat(25)
    }

    private fun attachesAndDetaches(useGl: Boolean, renderer: MpvViewRenderer) {
        var composed by mutableStateOf(true)
        var shown by mutableStateOf(true)
        var stats: (() -> MpvViewStats)? = null
        var core: Mpv? = null
        val window = UIWindow(frame = CGRectMake(0.0, 0.0, 320.0, 480.0))
        // A test binary has no Info.plist, so Compose must skip its check of the frame rate entry.
        window.rootViewController = ComposeUIViewController(configure = { enforceStrictPlistSanityCheck = false }) {
            if (composed) {
                val mpv = rememberMpv {
                    it.setOption("ao", "null").getOrThrow()
                    it.setOption("loop-file", "inf").getOrThrow()
                }
                core = mpv
                if (shown) MpvSurface(mpv, Modifier.size(64.dp, 48.dp), null, useGl) { stats = it }
            }
        }
        window.makeKeyAndVisible()
        waitUntil("the core") { core != null }
        val mpv = core!!
        mpv.command(MpvCommands.loadFile(clip())).getOrThrow()
        repeat(2) {
            waitUntil("frames of surface $it") { (stats?.invoke()?.framesShown ?: 0) > 3 }
            assertEquals(null, stats!!().failure)
            assertEquals(renderer, stats!!().renderer)
            stats = null
            shown = false
            NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.5))
            shown = true
        }
        composed = false
        waitUntil("the core to close") { mpv.isClosed }
        window.hidden = true
    }

    @Test
    fun openGlAttachesAndDetachesWithTheComposable(): Unit = attachesAndDetaches(useGl = true, MpvViewRenderer.OpenGl)

    @Test
    fun pixelFramesAttachAndDetachWithTheComposable(): Unit = attachesAndDetaches(useGl = false, MpvViewRenderer.Pixels)
}
