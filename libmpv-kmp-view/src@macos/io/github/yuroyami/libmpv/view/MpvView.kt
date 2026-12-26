package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.KiteGlNSView
import io.github.yuroyami.kitecanvas.surface.KiteSurfaceNSView
import io.github.yuroyami.kitecanvas.surface.LayerKind
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.libmpv.Mpv
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AppKit.NSView
import platform.AppKit.NSViewHeightSizable
import platform.AppKit.NSViewWidthSizable
import platform.CoreGraphics.CGRectZero
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Shows the video of [mpv] in [view], an AppKit view.
 *
 * ```kotlin
 * val mpv = Mpv.create().apply { initialize().getOrThrow() }
 * val video = MpvView(mpv)
 * parent.addSubview(video.view)
 * mpv.command(MpvCommands.loadFile(path))
 * ```
 *
 * mpv draws with OpenGL when [renderer] is [MpvViewRenderer.OpenGl]. When OpenGL does not start, the view changes to
 * [MpvViewRenderer.Pixels] by itself, and [stats] says why.
 *
 * Use it on the main thread. The view can leave its window and come back. When you are done, call [close], then close the
 * core, which this class does not own. [MpvGlClient] and [MpvPixelClient] describe how the frames reach the screen. The
 * constructor throws [IllegalStateException] when [mpv] is closed or not initialised.
 */
@OptIn(ExperimentalForeignApi::class)
public class MpvView(
    /** The core whose video shows here. */
    public val mpv: Mpv,
    private val scale: FrameScale = FrameScale.Fit,
    renderer: MpvViewRenderer = MpvViewRenderer.OpenGl,
) : AutoCloseable {
    private val statsFlow = MutableStateFlow(MpvViewStats())
    private var gl: KiteGlNSView? = null
    private var pixels: KiteSurfaceNSView? = null
    private var pixelClient: MpvPixelClient? = null
    private var closed = false

    /** The `NSView` to add to a window. */
    public val view: NSView = NSView(frame = CGRectZero.readValue())

    /** The counters, the active renderer and the failure. */
    public val stats: StateFlow<MpvViewStats> = statsFlow.asStateFlow()

    init {
        check(mpv.isInitialized && !mpv.isClosed) { "initialize() this Mpv before it shows video" }
        if (renderer == MpvViewRenderer.OpenGl) {
            gl = KiteGlNSView().also { host ->
                add(host)
                host.client = MpvGlClient(mpv, scale, statsFlow) { reason ->
                    // The failure comes on the render thread of the host.
                    dispatch_async(dispatch_get_main_queue()) { fallBack(reason) }
                }
            }
        } else {
            showPixels()
        }
    }

    private fun add(host: NSView) {
        host.setFrame(view.bounds)
        host.autoresizingMask = NSViewWidthSizable or NSViewHeightSizable
        view.addSubview(host)
    }

    private fun showPixels() {
        val client = MpvPixelClient(mpv, scale, statsFlow)
        pixelClient = client
        pixels = KiteSurfaceNSView(LayerKind.Plain).also { host ->
            add(host)
            host.client = client
        }
    }

    private fun dropGl() {
        gl?.let { host ->
            host.client = null
            host.removeFromSuperview()
        }
        gl = null
    }

    private fun fallBack(reason: String) {
        if (closed || gl == null || mpv.isClosed) return
        dropGl()
        statsFlow.value = MpvViewStats(fallbackReason = reason)
        showPixels()
    }

    /** Takes the video off [view] and stops the renderer. The core plays on. Safe to call twice. */
    override fun close() {
        closed = true
        dropGl()
        pixels?.client = null
        pixelClient?.close()
    }
}
