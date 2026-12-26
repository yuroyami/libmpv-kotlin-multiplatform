package io.github.yuroyami.libmpv.jni

import io.github.yuroyami.libmpv.stream.MpvStreamProvider

/**
 * The libmpv client API, one function per call, every handle a `Long`.
 *
 * Nodes cross as byte arrays in the format `node_codec.cpp` and `NodeCodec.kt` share. Functions
 * returning `Int` return the `mpv_error` code. Nothing here validates a handle: a wrong or closed
 * handle is undefined behaviour in libmpv, which is why `Mpv` owns every handle and this object
 * is opt-in.
 *
 * On the JVM and Android the functions are JNI calls into `libmpv_kmp_jni`, and Android's own calls
 * live in `MpvAndroidNative`. On macOS and iOS they call libmpv directly, through cinterop.
 */
@MpvNativeApi
public expect object MpvNative {
    public fun clientApiVersion(): Long
    public fun create(): Long
    public fun createClient(handle: Long, name: String?): Long
    public fun createWeakClient(handle: Long, name: String?): Long
    public fun clientName(handle: Long): String
    public fun clientId(handle: Long): Long
    public fun initialize(handle: Long): Int
    public fun destroy(handle: Long)
    public fun terminateDestroy(handle: Long)
    public fun loadConfigFile(handle: Long, path: String): Int
    public fun timeUs(handle: Long): Long

    public fun setOptionString(handle: Long, name: String, value: String): Int
    public fun setOptionNode(handle: Long, name: String, node: ByteArray): Int

    public fun command(handle: Long, args: Array<String>): Int
    /** Returns a result envelope: `i32` error, then the result node. */
    public fun commandNode(handle: Long, args: ByteArray): ByteArray
    public fun commandString(handle: Long, command: String): Int
    public fun commandAsync(handle: Long, replyId: Long, args: Array<String>): Int
    public fun commandNodeAsync(handle: Long, replyId: Long, args: ByteArray): Int
    public fun abortAsyncCommand(handle: Long, replyId: Long)

    /** Returns a result envelope: `i32` error, then the property as a node. */
    public fun getPropertyNode(handle: Long, name: String): ByteArray
    public fun getPropertyString(handle: Long, name: String): String?
    public fun getPropertyOsdString(handle: Long, name: String): String?
    public fun setPropertyNode(handle: Long, name: String, node: ByteArray): Int
    public fun setPropertyString(handle: Long, name: String, value: String): Int
    public fun getPropertyAsync(handle: Long, replyId: Long, name: String): Int
    public fun setPropertyAsync(handle: Long, replyId: Long, name: String, node: ByteArray): Int
    public fun delProperty(handle: Long, name: String): Int
    public fun observeProperty(handle: Long, replyId: Long, name: String, format: Int): Int
    public fun unobserveProperty(handle: Long, replyId: Long): Int

    public fun requestEvent(handle: Long, eventId: Int, enable: Boolean): Int
    public fun requestLogMessages(handle: Long, minLevel: String): Int
    /** Blocks up to [timeoutSeconds]. Returns an event envelope: `i32` id, `i64` reply id, `i32` error, then the event node. */
    public fun waitEvent(handle: Long, timeoutSeconds: Double): ByteArray
    public fun wakeup(handle: Long)

    public fun hookAdd(handle: Long, replyId: Long, name: String, priority: Int): Int
    public fun hookContinue(handle: Long, hookId: Long): Int

    public fun errorString(code: Int): String
    public fun eventName(eventId: Int): String

    // The software render context of `render.h`. Every function but [renderWake] runs on one thread at a time.

    /** Creates a software render context on the core of [handle]. Returns the context, or a negative `mpv_error` code in the `Int` range. A context address can be negative too (Android tags the top byte), but never in that range. */
    public fun renderCreate(handle: Long): Long

    /** Frees [render]. No call on it may run at the same time or come after. */
    public fun renderFree(render: Long)

    /**
     * Blocks up to [timeoutMs] for mpv's update callback, then returns what `mpv_render_context_update` answers.
     * Returns 0 when the time runs out.
     */
    public fun renderWait(render: Long, timeoutMs: Int): Long

    /** Makes a [renderWait] return at once, from any thread. */
    public fun renderWake(render: Long)

    /**
     * Renders the current frame into [pixels], starting at byte [offset], with rows [stride] bytes apart.
     * [format] is one of `rgb0`, `bgr0`, `0bgr` and `0rgb`. Returns the `mpv_error` code. Nothing is checked here.
     * On the JVM and Android, mpv renders into aligned native memory of the context, and the rows are then copied
     * into [pixels], so no array is pinned during the render. On macOS and iOS, mpv writes into [pixels] directly.
     */
    public fun renderFrame(render: Long, width: Int, height: Int, format: String, pixels: ByteArray, offset: Int, stride: Int): Int

    /** As [renderFrame], into an `IntArray`. [offset] and [stride] count bytes. */
    public fun renderFrameInts(render: Long, width: Int, height: Int, format: String, pixels: IntArray, offset: Int, stride: Int): Int

    /** Takes the current frame without drawing it. Returns the `mpv_error` code. */
    /** Registers [provider] for `protocol://` URIs on this core. The provider is held for the life of the core. */
    public fun streamCbAddRo(handle: Long, protocol: String, provider: MpvStreamProvider): Int

    /** mpv's text for an `mpv_error` code. */
    public fun renderSkip(render: Long): Int

    /** Tells mpv that the last rendered frame is on screen now. */
    public fun renderReportSwap(render: Long)
}
