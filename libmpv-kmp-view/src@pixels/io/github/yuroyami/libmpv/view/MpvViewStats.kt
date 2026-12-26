package io.github.yuroyami.libmpv.view

/** How a view draws the video. */
public enum class MpvViewRenderer {
    /** mpv draws with the GPU into an OpenGL or OpenGL ES surface. */
    OpenGl,

    /** mpv draws each frame on the CPU, and the view shows the pixels. It works everywhere and costs more. */
    Pixels,
}

/**
 * What the renderer of a view has done so far. [failure] says why it stopped, or is null while it works.
 *
 * @property framesShown The frames that mpv drew for the view.
 * @property framesSkipped The frames that passed while no surface was ready. [MpvViewRenderer.Pixels] counts them.
 * @property width The width of the last frame in pixels. With [MpvViewRenderer.OpenGl] it is the width of the surface.
 * @property height The height of the last frame in pixels, as [width].
 * @property failure Why the renderer stopped.
 * @property renderer The renderer that is active.
 * @property fallbackReason Why a view that wanted [MpvViewRenderer.OpenGl] shows [MpvViewRenderer.Pixels], or null.
 */
public data class MpvViewStats(
    val framesShown: Long = 0,
    val framesSkipped: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val failure: String? = null,
    val renderer: MpvViewRenderer = MpvViewRenderer.Pixels,
    val fallbackReason: String? = null,
)
