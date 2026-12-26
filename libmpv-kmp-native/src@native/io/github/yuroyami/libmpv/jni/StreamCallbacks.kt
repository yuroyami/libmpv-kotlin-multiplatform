package io.github.yuroyami.libmpv.jni

import io.github.yuroyami.libmpv.cinterop.MPV_ERROR_GENERIC
import io.github.yuroyami.libmpv.cinterop.MPV_ERROR_INVALID_PARAMETER
import io.github.yuroyami.libmpv.cinterop.MPV_ERROR_LOADING_FAILED
import io.github.yuroyami.libmpv.cinterop.MPV_ERROR_UNSUPPORTED
import io.github.yuroyami.libmpv.cinterop.mpv_stream_cb_add_ro
import io.github.yuroyami.libmpv.cinterop.mpv_stream_cb_info
import io.github.yuroyami.libmpv.stream.MpvStream
import io.github.yuroyami.libmpv.stream.MpvStreamProvider
import io.github.yuroyami.libmpv.stream.NativeStreamBuffer
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.alloc
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.free
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toKString
import platform.posix.pthread_mutex_destroy
import platform.posix.pthread_mutex_init
import platform.posix.pthread_mutex_lock
import platform.posix.pthread_mutex_t
import platform.posix.pthread_mutex_unlock

// The Kotlin/Native side of native/jni/stream_cb.cpp: the same owners, locks and answers to mpv.

/** A pthread mutex: mpv calls in from its own threads, where no coroutine lock fits. */
internal class Mutex {
    private val mutex = nativeHeap.alloc<pthread_mutex_t>().also { pthread_mutex_init(it.ptr, null) }

    fun <R> withLock(block: () -> R): R {
        pthread_mutex_lock(mutex.ptr)
        try { return block() } finally { pthread_mutex_unlock(mutex.ptr) }
    }

    fun free() {
        pthread_mutex_destroy(mutex.ptr)
        nativeHeap.free(mutex)
    }
}

/**
 * What one core holds for the stream callbacks: its providers, and every stream it opened.
 * Both are freed only once the core has terminated, when mpv can call no callback any more.
 */
internal class StreamCore {
    val providers = mutableListOf<StableRef<Registration>>()
    val streams = mutableListOf<StableRef<OpenStream>>()

    /** After mpv_terminate_destroy: mpv opens no stream and calls no callback of this core any more. */
    fun free() {
        providers.forEach { it.dispose() }
        streams.forEach {
            it.get().lock.free()
            it.dispose()
        }
    }
}

/** A provider that mpv calls through [openStream]. It belongs to the core, whichever handle registered it. */
internal class Registration(val provider: MpvStreamProvider, val core: StreamCore)

/**
 * One open stream. mpv unlinks the cancel callback only after the close callback has returned, so a cancel can
 * still arrive then. Closing therefore clears [stream] under the lock, and this object stays until the core ends.
 */
internal class OpenStream(var stream: MpvStream?) {
    val lock = Mutex()
}

private val coresLock = Mutex()

/** Every live handle, mapped to its core. The clients of a core map to the same entry as the handle that owns it. */
private val cores = mutableMapOf<Long, StreamCore>()

internal fun streamOwnerCreated(handle: Long): Unit = coresLock.withLock { cores[handle] = StreamCore() }

internal fun streamClientCreated(parent: Long, client: Long): Unit = coresLock.withLock { cores[parent]?.let { cores[client] = it } }

/** For mpv_destroy: the core can run on for its other handles, so only the handle is forgotten. */
internal fun streamHandleDestroyed(handle: Long): Unit = coresLock.withLock { cores.remove(handle) }

/** For mpv_terminate_destroy: forgets every handle of the core, before mpv frees them. [StreamCore.free] follows once mpv has returned. */
internal fun streamOwnerTerminating(handle: Long): StreamCore? = coresLock.withLock {
    cores[handle]?.also { ending -> cores.entries.removeAll { it.value === ending } }
}

internal fun registerStreamProvider(handle: Long, protocol: String, provider: MpvStreamProvider): Int {
    val core = coresLock.withLock { cores[handle] } ?: return MPV_ERROR_INVALID_PARAMETER
    val registration = StableRef.create(Registration(provider, core))
    val r = mpv_stream_cb_add_ro(handle.toCPointer(), protocol, registration.asCPointer(), staticCFunction(::openStream))
    if (r < 0) registration.dispose() else coresLock.withLock { core.providers += registration }
    return r
}

private fun openStream(userData: COpaquePointer?, uri: CPointer<ByteVar>?, info: CPointer<mpv_stream_cb_info>?): Int {
    val registration = userData!!.asStableRef<Registration>().get()
    val stream: MpvStream
    val seekable: Boolean
    try {
        stream = registration.provider.open(uri!!.toKString()) ?: return MPV_ERROR_LOADING_FAILED
    } catch (_: Throwable) {
        return MPV_ERROR_LOADING_FAILED
    }
    try {
        seekable = stream.isSeekable
    } catch (_: Throwable) {
        quietly { stream.close() }
        return MPV_ERROR_LOADING_FAILED
    }
    val opened = StableRef.create(OpenStream(stream))
    coresLock.withLock { registration.core.streams += opened }
    with(info!!.pointed) {
        cookie = opened.asCPointer()
        read_fn = staticCFunction(::readStream)
        seek_fn = if (seekable) staticCFunction(::seekStream) else null
        size_fn = staticCFunction(::sizeStream)
        close_fn = staticCFunction(::closeStream)
        cancel_fn = staticCFunction(::cancelStream)
    }
    return 0
}

/** Runs [block] and drops its exception: mpv is C, and an exception must not cross it. */
private inline fun quietly(block: () -> Unit) {
    try { block() } catch (_: Throwable) {}
}

private fun opened(cookie: COpaquePointer?): OpenStream = cookie!!.asStableRef<OpenStream>().get()

private fun readStream(cookie: COpaquePointer?, buffer: CPointer<ByteVar>?, size: ULong): Long {
    val capacity = minOf(size, Int.MAX_VALUE.toULong()).toInt()
    val n = try {
        opened(cookie).stream!!.read(NativeStreamBuffer(buffer!!, capacity))
    } catch (_: Throwable) {
        return MPV_ERROR_GENERIC.toLong()
    }
    // A count larger than the buffer is a provider bug; mpv would take it as data it never got.
    return if (n < 0 || n > capacity) MPV_ERROR_GENERIC.toLong() else n.toLong()
}

private fun seekStream(cookie: COpaquePointer?, offset: Long): Long {
    val position = try { opened(cookie).stream!!.seek(offset) } catch (_: Throwable) { return MPV_ERROR_GENERIC.toLong() }
    return if (position < 0) MPV_ERROR_UNSUPPORTED.toLong() else position
}

private fun sizeStream(cookie: COpaquePointer?): Long {
    val size = try { opened(cookie).stream!!.size() } catch (_: Throwable) { -1L }
    return if (size < 0) MPV_ERROR_UNSUPPORTED.toLong() else size
}

private fun closeStream(cookie: COpaquePointer?) {
    val open = opened(cookie)
    open.lock.withLock {
        quietly { open.stream?.close() }
        open.stream = null
    }
}

/** Called by mpv from a thread other than the demuxer's, possibly during a read. */
private fun cancelStream(cookie: COpaquePointer?) {
    val open = opened(cookie)
    open.lock.withLock { quietly { open.stream?.cancel() } }
}
