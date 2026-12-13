package io.github.yuroyami.libmpv.view

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * One worker thread that runs the mpv calls of a surface in order, so the main thread never waits on a core with
 * no limit (#196). The thread ends after a few idle seconds and starts again for the next call.
 */
internal class SurfaceCalls(name: String, private val onError: (Throwable) -> Unit) {
    private val worker = ThreadPoolExecutor(0, 1, IDLE_SECONDS, TimeUnit.SECONDS, LinkedBlockingQueue()) { task ->
        Thread(task, name).apply { isDaemon = true }
    }

    /** Runs [block] after the calls before it, and returns at once. An exception of [block] goes to `onError`. */
    fun post(block: () -> Unit) {
        worker.execute {
            try {
                block()
            } catch (t: Throwable) {
                onError(t)
            }
        }
    }

    /**
     * Runs [block] after the calls before it, and waits up to [timeoutMillis] for it. Returns false when the time
     * ran out; [block] then still runs later. An exception of [block] reaches the caller.
     */
    fun runWithin(timeoutMillis: Long, block: () -> Unit): Boolean {
        val result = worker.submit(block)
        return try {
            result.get(timeoutMillis, TimeUnit.MILLISECONDS)
            true
        } catch (_: java.util.concurrent.TimeoutException) {
            false
        } catch (e: java.util.concurrent.ExecutionException) {
            throw e.cause ?: e
        }
    }

    private companion object {
        const val IDLE_SECONDS = 5L
    }
}
