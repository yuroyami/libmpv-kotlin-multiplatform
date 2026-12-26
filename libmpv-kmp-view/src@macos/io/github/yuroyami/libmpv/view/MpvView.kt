package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.KiteSurfaceNSView
import io.github.yuroyami.kitecanvas.surface.LayerKind
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.libmpv.Mpv
import kotlinx.coroutines.flow.StateFlow

/**
 * Shows the video of [mpv] in [view], a AppKit view.
 *
 * ```kotlin
 * val mpv = Mpv.create().apply { initialize().getOrThrow() }
 * val video = MpvView(mpv)
 * parent.addSubview(video.view)
 * mpv.command(MpvCommands.loadFile(path))
 * ```
 *
 * Use it on the main thread. The view can leave its window and come back. When you are done, call [close], then close the
 * core, which this class does not own. [MpvPixelClient] describes how the frames reach the screen, and what the
 * constructor throws.
 */
public class MpvView(
    /** The core whose video shows here. */
    public val mpv: Mpv,
    scale: FrameScale = FrameScale.Fit,
) : AutoCloseable {
    private val client = MpvPixelClient(mpv, scale)

    /** The `NSView` to add to a window. */
    public val view: KiteSurfaceNSView = KiteSurfaceNSView(LayerKind.Plain).also { it.client = client }

    /** The counters and the failure of the renderer. */
    public val stats: StateFlow<MpvViewStats> get() = client.stats

    /** Takes the video off [view] and stops the renderer. The core plays on. Safe to call twice. */
    override fun close() {
        view.client = null
        client.close()
    }
}
