package io.github.yuroyami.libmpv.view

import io.github.yuroyami.kitecanvas.surface.GlSurface
import io.github.yuroyami.kitecanvas.surface.GlSurfaceClient
import io.github.yuroyami.kitecanvas.surface.pixels.FrameScale
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvRenderContext
import io.github.yuroyami.libmpv.getOrThrow
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking

/**
 * Draws the video of [mpv] with the GPU into an OpenGL host of KiteCanvas. `MpvView` puts one on a host for you and falls
 * back to pixel frames. Use this class for a host of your own, such as the `KiteGlSurface` composable.
 *
 * [mpv] has to be initialised, and one core takes one renderer at a time. The renderer starts when the host has a context
 * and stops when the context goes. The core keeps its video track meanwhile, so the picture comes back with the next
 * context. Take the client off its host before you close the core.
 *
 * With [FrameScale.Fill], the client sets the `panscan` property of the core while it draws, and then puts it back.
 *
 * @property mpv The core whose video it shows.
 */
public class MpvGlClient internal constructor(
    public val mpv: Mpv,
    private val scale: FrameScale,
    private val statsFlow: MutableStateFlow<MpvViewStats>,
    private val onFailure: (String) -> Unit,
) : GlSurfaceClient {
    /** Starts nothing yet: the host does. [scale] says how the video fills the surface. */
    public constructor(mpv: Mpv, scale: FrameScale = FrameScale.Fit) : this(mpv, scale, MutableStateFlow(MpvViewStats()), {})

    init {
        statsFlow.update { it.copy(renderer = MpvViewRenderer.OpenGl) }
    }

    /** The counters and the failure, updated with each frame. */
    public val stats: StateFlow<MpvViewStats> = statsFlow.asStateFlow()

    // Set and cleared on the render thread of the host.
    @Volatile private var running: Running? = null

    /** One render context of mpv, and the thread that waits for its frames. */
    @OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
    private inner class Running(surface: GlSurface) {
        val context: MpvRenderContext = MpvRenderContext.createOpenGl(mpv)
        private val panscan = if (scale == FrameScale.Fill) mpv.getString("panscan") else null
        private val dispatcher = newSingleThreadContext("mpv-kmp-gl-wait")

        /** Ends the wait for frames, which holds the only thread of [dispatcher]. */
        @Volatile private var ending = false

        init {
            if (panscan != null) mpv.setString("panscan", "1")
            CoroutineScope(dispatcher).launch {
                while (!ending && !context.isClosed) if (context.waitForFrame(timeoutMillis = 100)) surface.requestFrame()
            }
        }

        fun close(isCurrent: Boolean) {
            panscan?.let { before -> val _ = runCatching { mpv.setString("panscan", before) } }
            if (isCurrent) {
                context.close()
            } else {
                // The render thread can still hold the lost context. A thread without one makes no GL call on it.
                ending = true
                context.wakeUp()
                runBlocking { CoroutineScope(dispatcher).launch { context.close() }.join() }
            }
            dispatcher.close()
        }
    }

    /** The host calls this on its render thread when the context is ready. */
    override fun onContextReady(surface: GlSurface) {
        try {
            running = Running(surface)
        } catch (cause: Exception) {
            return fail(cause)
        }
        surface.requestFrame()
    }

    /** The host calls this when the surface has a new size. */
    override fun onSurfaceResized(surface: GlSurface): Unit = surface.requestFrame()

    /** Draws the current frame. The host calls this on its render thread. */
    override fun onDrawFrame(surface: GlSurface): Boolean {
        val context = running?.context ?: return false
        try {
            context.renderToFramebuffer(surface.framebuffer, surface.widthPx, surface.heightPx).getOrThrow()
            context.reportSwap()
        } catch (cause: Exception) {
            // The core closed its context meanwhile: the normal end.
            if (context.isClosed) return false
            onContextGone(surface, isCurrent = true)
            fail(cause)
            return false
        }
        statsFlow.update { it.copy(framesShown = it.framesShown + 1, width = surface.widthPx, height = surface.heightPx) }
        return true
    }

    /** The host calls this before the context goes. */
    override fun onContextGone(surface: GlSurface, isCurrent: Boolean) {
        val ending = running ?: return
        running = null
        ending.close(isCurrent)
    }

    /** The host has no context. */
    override fun onContextFailed(cause: Throwable): Unit = fail(cause)

    private fun fail(cause: Throwable) {
        val message = cause.message ?: cause::class.simpleName ?: "OpenGL failed"
        statsFlow.update { it.copy(failure = message) }
        onFailure(message)
    }
}
