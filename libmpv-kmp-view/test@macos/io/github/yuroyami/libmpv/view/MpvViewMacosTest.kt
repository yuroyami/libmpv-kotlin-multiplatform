@file:OptIn(ExperimentalForeignApi::class)

package io.github.yuroyami.libmpv.view

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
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

    @Test
    fun theClipShowsAndComesBackAfterTheViewWasRemoved() {
        NSApplication.sharedApplication
        val window = NSWindow(
            contentRect = CGRectMake(-10_000.0, -10_000.0, 64.0, 48.0),
            styleMask = NSWindowStyleMaskBorderless, backing = NSBackingStoreBuffered, defer = false,
        ).also { it.releasedWhenClosed = false }
        val holder = NSView()
        window.contentView = holder
        playingCore().use { mpv ->
            val video = MpvView(mpv)
            video.view.setFrame(CGRectMake(0.0, 0.0, 64.0, 48.0))
            repeat(2) { round ->
                holder.addSubview(video.view)
                waitUntil("the colour of the clip, round $round") { TestClip.near(TestClip.ARGB, centre(video.view.surfaceLayer)) }
                video.view.removeFromSuperview()
                val skipped = video.stats.value.framesSkipped
                waitUntil("frames to be skipped") { video.stats.value.framesSkipped > skipped + 3 }
            }
            assertEquals(null, video.stats.value.failure)
            video.close()
            video.close()
        }
        window.close()
    }
}
