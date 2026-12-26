@file:OptIn(ExperimentalForeignApi::class)

package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.GlSurface
import io.github.yuroyami.kitecanvas.surface.GlSurfaceClient
import io.github.yuroyami.kitecanvas.surface.KiteGlUIView
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.getOrNull
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIView
import platform.UIKit.UIWindow
import platform.gles3.GL_FRAMEBUFFER
import platform.gles3.GL_RGBA
import platform.gles3.GL_UNSIGNED_BYTE
import platform.gles3.glBindFramebuffer
import platform.gles3.glReadPixels

/** The view in a window of the simulator. */
class MpvViewIosTest {
    private fun waitUntil(what: String, condition: () -> Boolean) {
        val start = TimeSource.Monotonic.markNow()
        while (!condition()) {
            // The simulator of a CI runner needs many seconds for its first GL context.
            assertTrue(start.elapsedNow().inWholeSeconds < 60, "waited 60 s for $what")
            NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.02))
        }
    }

    private fun show(view: UIView): UIWindow = UIWindow(frame = CGRectMake(0.0, 0.0, 64.0, 48.0)).also {
        view.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0))
        it.addSubview(view)
        view.layoutIfNeeded()
    }

    private fun post(name: String?): Unit = NSNotificationCenter.defaultCenter.postNotificationName(name!!, null)

    private fun Mpv.hasVideo(): Boolean = this[MpvProperties.CurrentTrackVideo].getOrNull() != null

    /** Reads the middle of each frame that [client] draws. */
    private class Reading(private val client: MpvGlClient) : GlSurfaceClient by client {
        @Volatile var middle = 0

        override fun onDrawFrame(surface: GlSurface): Boolean = client.onDrawFrame(surface).also { drawn ->
            if (!drawn) return@also
            glBindFramebuffer(GL_FRAMEBUFFER.toUInt(), surface.framebuffer.toUInt())
            memScoped {
                val rgba = allocArray<UByteVar>(4)
                glReadPixels(surface.widthPx / 2, surface.heightPx / 2, 1, 1, GL_RGBA.toUInt(), GL_UNSIGNED_BYTE.toUInt(), rgba)
                middle = (0xFF shl 24) or (rgba[0].toInt() shl 16) or (rgba[1].toInt() shl 8) or rgba[2].toInt()
            }
        }
    }

    @Test
    fun theClipReadsBackThroughOpenGlEs() = playingCore().use { mpv ->
        val client = Reading(MpvGlClient(mpv))
        val view = KiteGlUIView().also { it.client = client }
        val window = show(view)
        waitUntil("the colour of the clip") { TestClip.near(TestClip.ARGB, client.middle) }
        view.client = null
        assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the renderer dropped the video track")
        window.hidden = true
    }

    @Test
    fun theViewShowsWithEitherRenderer() {
        for (renderer in MpvViewRenderer.entries) playingCore().use { mpv ->
            val video = MpvView(mpv, renderer = renderer)
            val window = show(video.view)
            waitUntil("frames with $renderer, ${video.stats.value}") { video.stats.value.framesShown > 3 }
            assertEquals(renderer, video.stats.value.renderer, "fell back: ${video.stats.value.fallbackReason}")
            assertEquals(null, video.stats.value.failure)
            video.close()
            window.hidden = true
        }
    }

    @Test
    fun theBackgroundTurnsTheVideoTrackOffAndTheForegroundTurnsItOn() {
        for (renderer in MpvViewRenderer.entries) playingCore().use { mpv ->
            val video = MpvView(mpv, renderer = renderer)
            val window = show(video.view)
            waitUntil("frames with $renderer") { video.stats.value.framesShown > 3 }
            post(UIApplicationDidEnterBackgroundNotification)
            waitUntil("the video track to go") { !mpv.hasVideo() }
            post(UIApplicationWillEnterForegroundNotification)
            waitUntil("the video track to come back") { mpv.hasVideo() }
            val before = video.stats.value.framesShown
            waitUntil("frames after the background with $renderer, ${video.stats.value}") { video.stats.value.framesShown > before + 3 }
            video.close()
            window.hidden = true
        }
    }

    /** A view that goes in the background frees mpv's renderer with no GL call on the lost context. */
    @Test
    fun aViewThatClosesInTheBackgroundLeavesTheCoreUsable() = playingCore().use { mpv ->
        val first = MpvView(mpv, decodeInBackground = true)
        val window = show(first.view)
        waitUntil("frames") { first.stats.value.framesShown > 3 }
        post(UIApplicationDidEnterBackgroundNotification)
        assertTrue(mpv.hasVideo(), "decodeInBackground keeps the track")
        first.close()
        post(UIApplicationWillEnterForegroundNotification)
        val second = MpvView(mpv)
        window.addSubview(second.view.also { it.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0)) })
        second.view.layoutIfNeeded()
        waitUntil("frames of the second view") { second.stats.value.framesShown > 3 }
        second.close()
        window.hidden = true
    }
}
