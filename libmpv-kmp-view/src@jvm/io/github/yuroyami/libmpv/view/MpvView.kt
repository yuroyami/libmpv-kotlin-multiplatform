package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.AwtGlClient
import io.github.yuroyami.kitecanvas.surface.SurfaceCanvas
import io.github.yuroyami.kitecanvas.surface.SurfaceClient
import io.github.yuroyami.kitecanvas.surface.SurfaceSize
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.libmpv.Mpv
import java.awt.EventQueue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An AWT component that shows the video of [mpv], for Swing and AWT windows.
 *
 * ```kotlin
 * val mpv = Mpv.create().apply { initialize().getOrThrow() }
 * frame.add(MpvView(mpv))
 * mpv.command(MpvCommands.loadFile(path))
 * ```
 *
 * mpv draws with OpenGL on macOS, and on Linux with X11, when [renderer] is [MpvViewRenderer.OpenGl]. That needs the artifact
 * `io.github.yuroyami:kitecanvas-surface-natives-<system>` on the class path. On Windows, without the artifact, or when
 * OpenGL does not start, the view shows [MpvViewRenderer.Pixels], and [stats] says why.
 *
 * Use it on the AWT event thread. It is a heavyweight component, so it hides a Swing popup that overlaps it. The view can
 * leave its window and come back. When you are done, call [close], then close the core, which the view does not own.
 * [MpvGlClient] and [MpvPixelClient] describe how the frames reach the screen. The constructor throws
 * [IllegalStateException] when [mpv] is closed or not initialised.
 */
public class MpvView @JvmOverloads constructor(
    /** The core whose video shows here. */
    public val mpv: Mpv,
    private val scale: FrameScale = FrameScale.Fit,
    renderer: MpvViewRenderer = MpvViewRenderer.OpenGl,
) : SurfaceCanvas(), AutoCloseable {
    private val statsFlow = MutableStateFlow(MpvViewStats())

    /** The size of the surface while it is ready. */
    private var ready: SurfaceSize? = null
    private var closed = false
    private var pixels: MpvPixelClient? = null
    private var client: SurfaceClient

    /** The counters, the active renderer and the failure. */
    public val stats: StateFlow<MpvViewStats> = statsFlow.asStateFlow()

    init {
        check(mpv.isInitialized && !mpv.isClosed) { "initialize() this Mpv before it shows video" }
        client = when {
            renderer == MpvViewRenderer.Pixels -> pixelClient()
            !AwtGlClient.isSupported() -> pixelClient("KiteCanvas has no OpenGL host here. It needs macOS, or Linux with X11, and kitecanvas-surface-natives")
            else -> AwtGlClient(MpvGlClient(mpv, scale, statsFlow) { reason -> EventQueue.invokeLater { fallBack(reason) } })
        }
    }

    private fun pixelClient(reason: String? = null): MpvPixelClient {
        statsFlow.value = MpvViewStats(fallbackReason = reason)
        return MpvPixelClient(mpv, scale, statsFlow).also { pixels = it }
    }

    private fun fallBack(reason: String) {
        if (closed || pixels != null || mpv.isClosed) return
        val size = ready
        if (size != null) client.onSurfaceGone(this)
        client = pixelClient(reason)
        if (size != null) client.onSurfaceReady(this, size)
    }

    override fun onSurfaceReady(size: SurfaceSize) {
        ready = size
        if (!closed) client.onSurfaceReady(this, size)
    }

    override fun onSurfaceResized(size: SurfaceSize) {
        ready = size
        if (!closed) client.onSurfaceResized(this, size)
    }

    override fun onSurfaceRedrawNeeded() {
        if (!closed) client.onSurfaceRedrawNeeded(this)
    }

    override fun onSurfaceGone() {
        ready = null
        if (!closed) client.onSurfaceGone(this)
    }

    /** Stops the video of this view. The core plays on. Safe to call twice. */
    override fun close() {
        if (closed) return
        closed = true
        if (ready != null) client.onSurfaceGone(this)
        pixels?.close()
    }
}
