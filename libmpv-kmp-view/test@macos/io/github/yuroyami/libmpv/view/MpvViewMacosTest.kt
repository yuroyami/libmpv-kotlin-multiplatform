@file:OptIn(ExperimentalForeignApi::class)

package io.github.yuroyami.libmpv.view

import kotlin.concurrent.Volatile
import kotlin.test.Test
import io.github.yuroyami.kitecanvas.surface.GlSurface
import io.github.yuroyami.kitecanvas.surface.GlSurfaceClient
import io.github.yuroyami.kitecanvas.surface.KiteGlNSView
import io.github.yuroyami.kitecanvas.surface.KiteSurfaceNSView
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.getOrNull
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.objcPtr
import kotlinx.cinterop.reinterpret
import platform.AppKit.NSApplication
import platform.AppKit.NSBackingStoreBuffered
import platform.AppKit.NSView
import platform.AppKit.NSWindow
import platform.AppKit.NSWindowStyleMaskBorderless
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.IOSurface.*
import platform.QuartzCore.CALayer

/** The view in an offscreen AppKit window. */
class MpvViewMacosTest {
    /** Turns the main run loop until [condition] holds: a frame from another thread shows on the next turn. */
    private fun waitUntil(what: String, condition: () -> Boolean) {
        val start = TimeSource.Monotonic.markNow()
        while (!condition()) {
            assertTrue(start.elapsedNow().inWholeSeconds < 20, "waited 20 s for $what")
            NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.02))
        }
    }

    /** The colour in the middle of what [layer] draws. */
    private fun centre(layer: CALayer): Int = memScoped {
        val bytes = allocArray<UByteVar>(64 * 48 * 4)
        val space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB)
        val context = CGBitmapContextCreate(bytes, 64u, 48u, 8u, 256u, space, CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value)
        layer.renderInContext(context)
        CGContextRelease(context)
        CGColorSpaceRelease(space)
        val at = (24 * 64 + 32) * 4
        (bytes[at + 3].toInt() shl 24) or (bytes[at].toInt() shl 16) or (bytes[at + 1].toInt() shl 8) or bytes[at + 2].toInt()
    }

    /** The colour in the middle of the IOSurface that a layer under [layer] shows, or null while none does. */
    private fun shownBySurface(layer: CALayer): Int? {
        layer.contents?.let { contents ->
            val surface: IOSurfaceRef = interpretCPointer(contents.objcPtr()) ?: return null
            IOSurfaceLock(surface, kIOSurfaceLockReadOnly, null)
            val at = IOSurfaceGetHeight(surface).toInt() / 2 * IOSurfaceGetBytesPerRow(surface).toInt() + IOSurfaceGetWidth(surface).toInt() / 2 * 4
            val bgra = IOSurfaceGetBaseAddress(surface)!!.reinterpret<UByteVar>()
            val argb = (0xFF shl 24) or (bgra[at + 2].toInt() shl 16) or (bgra[at + 1].toInt() shl 8) or bgra[at].toInt()
            IOSurfaceUnlock(surface, kIOSurfaceLockReadOnly, null)
            return argb
        }
        return layer.sublayers?.firstNotNullOfOrNull { shownBySurface(it as CALayer) }
    }

    /** A virtual machine, such as the macOS runner of CI, can have no OpenGL. The view must then have fallen back for that reason alone. */
    private fun rendererHere(wanted: MpvViewRenderer, stats: MpvViewStats): MpvViewRenderer {
        val noContext = wanted == MpvViewRenderer.OpenGl && stats.fallbackReason?.contains("macOS gave no OpenGL") == true
        if (noContext) println("this machine has no OpenGL, so the view shows pixel frames: ${stats.fallbackReason}")
        return if (noContext) MpvViewRenderer.Pixels else wanted
    }

    private fun shown(video: MpvView): Int? {
        val host = video.view.subviews.single() as NSView
        return if (host is KiteSurfaceNSView) centre(host.surfaceLayer) else shownBySurface(host.layerTree())
    }

    private fun inAWindow(test: (NSView) -> Unit) {
        NSApplication.sharedApplication
        val window = NSWindow(
            contentRect = CGRectMake(-10_000.0, -10_000.0, 64.0, 48.0),
            styleMask = NSWindowStyleMaskBorderless, backing = NSBackingStoreBuffered, defer = false,
        ).also { it.releasedWhenClosed = false }
        val holder = NSView()
        window.contentView = holder
        test(holder)
        window.close()
    }

    @Test
    fun theClipShowsAsPixelsAndComesBackAfterTheViewWasRemoved() = inAWindow { holder ->
        playingCore().use { mpv ->
            val video = MpvView(mpv, renderer = MpvViewRenderer.Pixels)
            video.view.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0))
            repeat(2) { round ->
                holder.addSubview(video.view)
                val layer = (video.view.subviews.single() as KiteSurfaceNSView).surfaceLayer
                waitUntil("the colour of the clip, round $round") { TestClip.near(TestClip.ARGB, centre(layer)) }
                video.view.removeFromSuperview()
                val skipped = video.stats.value.framesSkipped
                waitUntil("frames to be skipped") { video.stats.value.framesSkipped > skipped + 3 }
            }
            assertEquals(null, video.stats.value.failure)
            assertEquals(MpvViewRenderer.Pixels, video.stats.value.renderer)
            video.close()
            video.close()
        }
    }

    @Test
    fun theClipShowsThroughOpenGlAndTheTrackStaysAfterTheClose() = inAWindow { holder ->
        playingCore().use { mpv ->
            val video = MpvView(mpv)
            video.view.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0))
            repeat(2) { round ->
                holder.addSubview(video.view)
                val before = video.stats.value.framesShown
                waitUntil("the colour of the clip, round $round, ${video.stats.value}") {
                    video.stats.value.framesShown > before + 3 && shown(video)?.let { TestClip.near(TestClip.ARGB, it) } == true
                }
                video.view.removeFromSuperview()
            }
            assertEquals(rendererHere(MpvViewRenderer.OpenGl, video.stats.value), video.stats.value.renderer, "fell back: ${video.stats.value.fallbackReason}")
            assertEquals(null, video.stats.value.failure)
            holder.addSubview(video.view)
            video.close()
            video.close()
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the view dropped the video track")
        }
    }

    /** Tells [client] on the render thread that the context is lost, after three frames. */
    private class Losing(val client: MpvGlClient) : GlSurfaceClient by client {
        @Volatile var gone = false

        override fun onDrawFrame(surface: GlSurface): Boolean {
            if (client.stats.value.framesShown < 3 || gone) return client.onDrawFrame(surface)
            client.onContextGone(surface, isCurrent = false)
            gone = true
            return false
        }
    }

    /** iOS takes the context away in the background, and any driver can lose one. */
    @Test
    fun aLostContextEndsTheRendererAndTheCoreTakesTheNext() = inAWindow { holder ->
        playingCore().use { mpv ->
            val losing = Losing(MpvGlClient(mpv))
            val host = KiteGlNSView().also { it.client = losing }
            host.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0))
            holder.addSubview(host)
            waitUntil("the first frame") { losing.client.stats.value.framesShown > 0 || losing.client.stats.value.failure != null }
            val failure = losing.client.stats.value.failure
            if (failure != null) {
                assertTrue("macOS gave no OpenGL" in failure, failure)
                host.client = null
                return@use println("skipped: $failure")
            }
            waitUntil("the renderer to end") { losing.gone }
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "the lost context dropped the video track")
            val next = MpvGlClient(mpv)
            host.client = next
            waitUntil("frames of the next renderer") { next.stats.value.framesShown > 3 }
            host.client = null
        }
    }

    /** The core goes first: the view stops with it, and nothing crashes. */
    @Test
    fun aCoreThatClosesBeforeItsViewEndsTheVideo() = inAWindow { holder ->
        val mpv = playingCore()
        val video = MpvView(mpv)
        video.view.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0))
        holder.addSubview(video.view)
        waitUntil("a frame") { video.stats.value.framesShown > 0 }
        mpv.close()
        video.close()
        assertEquals(null, video.stats.value.failure)
    }

    private fun NSView.layerTree(): CALayer = layer ?: (subviews.first() as NSView).layerTree()
}
