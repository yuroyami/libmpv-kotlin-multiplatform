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
    /** The version of the client API, `mpv_client_api_version`: the major number in the upper 16 bits, the minor in the lower. */
    public fun clientApiVersion(): Long
    /** Creates a core and returns its handle, or 0 when mpv cannot create one. */
    public fun create(): Long
    /** Creates another client of the core of [handle], or 0. mpv makes up the name when [name] is null. */
    public fun createClient(handle: Long, name: String?): Long
    /** As [createClient], but the core can end while this client still exists. */
    public fun createWeakClient(handle: Long, name: String?): Long
    /** The unique name of the client. */
    public fun clientName(handle: Long): String
    /** The unique id of the client. */
    public fun clientId(handle: Long): Long
    /** Starts the core. Set the options that cannot change later before this call. */
    public fun initialize(handle: Long): Int
    /** Destroys the client. The core ends with its last client that is not weak. */
    public fun destroy(handle: Long)
    /** Ends the core and waits until all its clients are destroyed. */
    public fun terminateDestroy(handle: Long)
    /** Reads the options of the configuration file at [path]. */
    public fun loadConfigFile(handle: Long, path: String): Int
    /** mpv's internal time in microseconds. Its start point has no meaning. */
    public fun timeUs(handle: Long): Long

    /** Sets an option as text, before or after [initialize]. */
    public fun setOptionString(handle: Long, name: String, value: String): Int
    /** Sets an option as an encoded node. */
    public fun setOptionNode(handle: Long, name: String, node: ByteArray): Int

    /** Runs a command and waits for it. The first element of [args] is its name. */
    public fun command(handle: Long, args: Array<String>): Int
    /** Returns a result envelope: `i32` error, then the result node. */
    public fun commandNode(handle: Long, args: ByteArray): ByteArray
    /** Runs a command that is written as in `input.conf`. */
    public fun commandString(handle: Long, command: String): Int
    /** Starts a command. Its result comes as an event with [replyId]. */
    public fun commandAsync(handle: Long, replyId: Long, args: Array<String>): Int
    /** As [commandAsync], with the arguments as an encoded node. */
    public fun commandNodeAsync(handle: Long, replyId: Long, args: ByteArray): Int
    /** Asks mpv to stop every asynchronous command that was started with [replyId]. */
    public fun abortAsyncCommand(handle: Long, replyId: Long)

    /** Returns a result envelope: `i32` error, then the property as a node. */
    public fun getPropertyNode(handle: Long, name: String): ByteArray
    /** The property as text, or null when it has no value. */
    public fun getPropertyString(handle: Long, name: String): String?
    /** The property as text for a reader, for example `00:01:23` for a time. */
    public fun getPropertyOsdString(handle: Long, name: String): String?
    /** Sets a property from an encoded node. */
    public fun setPropertyNode(handle: Long, name: String, node: ByteArray): Int
    /** Sets a property from text. */
    public fun setPropertyString(handle: Long, name: String, value: String): Int
    /** Reads a property. The value comes as an event with [replyId]. */
    public fun getPropertyAsync(handle: Long, replyId: Long, name: String): Int
    /** Sets a property. The result comes as an event with [replyId]. */
    public fun setPropertyAsync(handle: Long, replyId: Long, name: String, node: ByteArray): Int
    /** Deletes a property. Only entries below `user-data` can be deleted. */
    public fun delProperty(handle: Long, name: String): Int
    /** Sends an event with [replyId] for each change of the property. [format] is an `mpv_format` value. */
    public fun observeProperty(handle: Long, replyId: Long, name: String, format: Int): Int
    /** Ends every observation that was started with [replyId]. Returns how many there were, or an error. */
    public fun unobserveProperty(handle: Long, replyId: Long): Int

    /** Turns one kind of event on or off. */
    public fun requestEvent(handle: Long, eventId: Int, enable: Boolean): Int
    /** Asks for log lines of [minLevel] and more important ones, as events. */
    public fun requestLogMessages(handle: Long, minLevel: String): Int
    /** Blocks up to [timeoutSeconds]. Returns an event envelope: `i32` id, `i64` reply id, `i32` error, then the event node. */
    public fun waitEvent(handle: Long, timeoutSeconds: Double): ByteArray
    /** Ends a [waitEvent] that runs on another thread. Any thread may call it. */
    public fun wakeup(handle: Long)

    /** Adds a hook, a point where mpv waits for the client. Each run comes as an event with [replyId]. */
    public fun hookAdd(handle: Long, replyId: Long, name: String, priority: Int): Int
    /** Lets mpv go on after the hook run [hookId]. */
    public fun hookContinue(handle: Long, hookId: Long): Int

    /** Registers [provider] for `protocol://` URIs on this core. The provider is held for the life of the core. */
    public fun streamCbAddRo(handle: Long, protocol: String, provider: MpvStreamProvider): Int

    /** mpv's text for an `mpv_error` code. */
    public fun errorString(code: Int): String
    /** mpv's name for an `mpv_event_id`. */
    public fun eventName(eventId: Int): String

    // The render context of `render.h`. Every function but [renderWake] runs on one thread at a time.

    /** Creates a software render context on the core of [handle]. Returns the context, or a negative `mpv_error` code in the `Int` range. A context address can be negative too (Android tags the top byte), but never in that range. */
    public fun renderCreate(handle: Long): Long

    /**
     * Creates a render context on the core of [handle] for the OpenGL context that is current on this thread. The answer
     * is as in [renderCreate]. With no current context it is `MPV_ERROR_UNSUPPORTED`.
     */
    public fun renderCreateGl(handle: Long): Long

    /**
     * Draws the current frame into [framebuffer] of the OpenGL context of [render], which must be current. [flip] is true
     * when the origin of the framebuffer is its lower left corner. Returns the `mpv_error` code.
     */
    public fun renderFramebuffer(render: Long, framebuffer: Int, width: Int, height: Int, flip: Boolean): Int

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
    public fun renderSkip(render: Long): Int

    /** Tells mpv that the last rendered frame is on screen now. */
    public fun renderReportSwap(render: Long)
}
