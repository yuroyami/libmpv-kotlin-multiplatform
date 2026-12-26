package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.KiteGlUIView
import io.github.yuroyami.kitecanvas.surface.KiteSurfaceUIView
import io.github.yuroyami.kitecanvas.surface.LayerKind
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.UIKit.UIView
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.CoreGraphics.CGRectZero
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Shows the video of [mpv] in [view], a UIKit view.
 *
 * ```kotlin
 * val mpv = Mpv.create().apply { initialize().getOrThrow() }
 * val video = MpvView(mpv)
 * parent.addSubview(video.view)
 * mpv.command(MpvCommands.loadFile(path))
 * ```
 *
 * mpv draws with OpenGL ES when [renderer] is [MpvViewRenderer.OpenGl]. When OpenGL ES does not start, the view changes to
 * [MpvViewRenderer.Pixels] by itself, and [stats] says why.
 *
 * In the background, iOS allows no drawing. The view then turns the video track off, so mpv does not decode it, and the sound
 * goes on. The track comes back with the app. [decodeInBackground] true keeps the track on.
 *
 * Use it on the main thread. The view can leave its window and come back. When you are done, call [close], then close the
 * core, which this class does not own. [MpvGlClient] and [MpvPixelClient] describe how the frames reach the screen. The
 * constructor throws [IllegalStateException] when [mpv] is closed or not initialised.
 */
@OptIn(ExperimentalForeignApi::class, InternalLibmpvKmpApi::class)
public class MpvView(
    /** The core whose video shows here. */
    public val mpv: Mpv,
    private val scale: FrameScale = FrameScale.Fit,
    renderer: MpvViewRenderer = MpvViewRenderer.OpenGl,
    decodeInBackground: Boolean = false,
) : AutoCloseable {
    private val statsFlow = MutableStateFlow(MpvViewStats())
    private var gl: KiteGlUIView? = null
    private var pixels: KiteSurfaceUIView? = null
    private var pixelClient: MpvPixelClient? = null
    private var closed = false

    /** The `UIView` to add to a window. */
    public val view: UIView = UIView(frame = CGRectZero.readValue())

    /** The counters, the active renderer and the failure. */
    public val stats: StateFlow<MpvViewStats> = statsFlow.asStateFlow()

    private val background = if (decodeInBackground) null else VideoTrackInBackground(mpv)

    init {
        check(mpv.isInitialized && !mpv.isClosed) { "initialize() this Mpv before it shows video" }
        if (renderer == MpvViewRenderer.OpenGl) {
            gl = KiteGlUIView().also { host ->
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

    private fun add(host: UIView) {
        host.setFrame(view.bounds)
        host.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        view.addSubview(host)
    }

    private fun showPixels() {
        val client = MpvPixelClient(mpv, scale, statsFlow)
        pixelClient = client
        pixels = KiteSurfaceUIView(LayerKind.Plain).also { host ->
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
        background?.close()
        dropGl()
        pixels?.client = null
        pixelClient?.close()
    }
}
