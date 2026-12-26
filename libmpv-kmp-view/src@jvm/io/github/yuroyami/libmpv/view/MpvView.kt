package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.SurfaceCanvas
import io.github.yuroyami.kitecanvas.surface.SurfaceSize
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.libmpv.Mpv
import kotlinx.coroutines.flow.StateFlow

/**
 * An AWT component that shows the video of [mpv], for Swing and AWT windows.
 *
 * ```kotlin
 * val mpv = Mpv.create().apply { initialize().getOrThrow() }
 * frame.add(MpvView(mpv))
 * mpv.command(MpvCommands.loadFile(path))
 * ```
 *
 * Use it on the AWT event thread. It is a heavyweight component, so it hides a Swing popup that overlaps it. The view can
 * leave its window and come back. When you are done, call [close], then close the core, which the view does not own.
 * [MpvPixelClient] describes how the frames reach the screen, and what the constructor throws.
 */
public class MpvView @JvmOverloads constructor(
    /** The core whose video shows here. */
    public val mpv: Mpv,
    scale: FrameScale = FrameScale.Fit,
) : SurfaceCanvas(), AutoCloseable {
    private val client = MpvPixelClient(mpv, scale)

    /** The counters and the failure of the renderer. */
    public val stats: StateFlow<MpvViewStats> get() = client.stats

    override fun onSurfaceReady(size: SurfaceSize): Unit = client.onSurfaceReady(this, size)
    override fun onSurfaceResized(size: SurfaceSize): Unit = client.onSurfaceResized(this, size)
    override fun onSurfaceRedrawNeeded(): Unit = client.onSurfaceRedrawNeeded(this)
    override fun onSurfaceGone(): Unit = client.onSurfaceGone(this)

    /** Stops the video of this view. The core plays on. Safe to call twice. */
    override fun close(): Unit = client.close()
}
