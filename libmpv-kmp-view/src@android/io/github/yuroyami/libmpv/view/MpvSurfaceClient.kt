package io.github.yuroyami.libmpv.view

import android.util.Log
import android.view.Surface
import io.github.yuroyami.kitecanvas.surface.SurfaceClient
import io.github.yuroyami.kitecanvas.surface.SurfaceSize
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
 *
 * The calls run in order on a thread of this client, because a core that stops answering would hold the
 * main thread in each of them. [onSurfaceGone] waits for the detach, but at most [GONE_TIMEOUT_MS]: the
 * host must stop drawing before it returns, and a core that does not answer in that time draws nothing.
 *
 * On API 30 and later the client also asks Android for a display rate that suits the `container-fps` of the
 * file, with `Surface.setFrameRate`, and clears the request when the surface goes.
 */
@InternalLibmpvKmpApi
public class MpvSurfaceClient(
    /** The core that draws into the surface. */
    public val mpv: Mpv,
    private val vo: VideoOutput,
) : SurfaceClient {

    private val calls = SurfaceCalls("mpv-kmp-surface-${mpv.clientName}") { e ->
        Log.e("libmpv-kmp", "a surface call to mpv failed", e)
    }

    private val frameRate = FrameRateHint(mpv)

    /** The host calls this when the surface can be drawn on. */
    override fun onSurfaceReady(surface: Surface, size: SurfaceSize) {
        if (!mpv.isClosed) frameRate.start(surface)
        calls.post {
            ifOpen {
                mpv.attachSurface(surface, vo.value)
                mpv.set(MpvProperties.AndroidSurfaceSize, "${size.widthPx}x${size.heightPx}")
            }
        }
    }

    /** The host calls this when the surface has a new size. */
    override fun onSurfaceResized(surface: Surface, size: SurfaceSize) {
        calls.post {
            ifOpen { if (mpv.attachedSurface === surface) mpv.set(MpvProperties.AndroidSurfaceSize, "${size.widthPx}x${size.heightPx}") }
        }
    }

    // detachSurface sets vo to null before it returns, so mpv stops drawing before the host releases the surface.
    /** The host calls this before the surface goes away. */
    override fun onSurfaceGone(surface: Surface) {
        frameRate.stop(surface)
        val detached = calls.runWithin(GONE_TIMEOUT_MS) {
            ifOpen { if (mpv.attachedSurface === surface) mpv.detachSurface() }
        }
        if (!detached) {
            Log.w("libmpv-kmp", "mpv did not let go of its surface in $GONE_TIMEOUT_MS ms; the core does not answer")
        }
    }

    private companion object {
        /** How long [onSurfaceGone] waits for a core to detach. Android reports a frozen app after 5 seconds. */
        const val GONE_TIMEOUT_MS = 2_000L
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
