package io.github.yuroyami.libmpv.view

import android.view.Surface
import io.github.yuroyami.kitecanvas.surface.SurfaceClient
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.VideoOutput
import io.github.yuroyami.libmpv.attachSurface
import io.github.yuroyami.libmpv.attachedSurface
import io.github.yuroyami.libmpv.detachSurface

/**
 * The mpv side of a surface's life: attach it with [vo], send its size as `android-surface-size`,
 * and detach it. `MpvView` and `MpvSurface` both hand their surface to this client, so the mpv calls
 * exist once. Only the attached surface can resize or detach, so a surface that goes after another
 * took over leaves the new one alone. A closed core ignores all three calls.
 */
@InternalLibmpvKmpApi
public class MpvSurfaceClient(
    /** The core that draws into the surface. */
    public val mpv: Mpv,
    private val vo: VideoOutput,
) : SurfaceClient<Surface> {

    override fun onSurfaceReady(surface: Surface, widthPx: Int, heightPx: Int) {
        ifOpen {
            mpv.attachSurface(surface, vo.value)
            if (widthPx > 0 && heightPx > 0) mpv.set(MpvProperties.AndroidSurfaceSize, "${widthPx}x$heightPx")
        }
    }

    override fun onSurfaceResized(surface: Surface, widthPx: Int, heightPx: Int) {
        ifOpen { if (mpv.attachedSurface === surface) mpv.set(MpvProperties.AndroidSurfaceSize, "${widthPx}x$heightPx") }
    }

    // detachSurface sets vo to null before it returns, so mpv stops drawing before the host releases the surface.
    override fun onSurfaceGone(surface: Surface) {
        ifOpen { if (mpv.attachedSurface === surface) mpv.detachSurface() }
    }

    /** A late surface callback can reach a core that has closed, or is closing; there is nothing left to do. */
    private inline fun ifOpen(block: () -> Unit) {
        if (mpv.isClosed) return
        try {
            block()
        } catch (e: IllegalStateException) {
            if (!mpv.isClosed) throw e
        }
    }
}
