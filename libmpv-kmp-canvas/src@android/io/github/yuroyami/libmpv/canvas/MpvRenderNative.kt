package io.github.yuroyami.libmpv.canvas

/** mpv's OpenGL render context. Every call but [waitUpdate] and [wake] runs on the GL thread of a KiteCanvas `GpuImage`. */
internal object MpvRenderNative {
    init { System.loadLibrary("mpv_kmp_render") }
    /** Needs the GL context current. Throws [MpvRendererException] when mpv refuses the context. */
    external fun create(mpvHandle: Long): Long
    /** True when mpv asked for an update within [timeoutMs], or [wake] ran. */
    external fun waitUpdate(handle: Long, timeoutMs: Int): Boolean
    external fun wake(handle: Long)
    external fun update(handle: Long): Int
    external fun render(handle: Long, framebuffer: Int, width: Int, height: Int)
    external fun skip(handle: Long)
    external fun destroy(handle: Long)
    const val UPDATE_FRAME = 1
}
