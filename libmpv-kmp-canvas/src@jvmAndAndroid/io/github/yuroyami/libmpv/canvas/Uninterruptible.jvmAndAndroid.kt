package io.github.yuroyami.libmpv.canvas

import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

internal actual fun <T> runBlockingUninterruptibly(block: suspend CoroutineScope.() -> T): T = uninterruptibly { runBlocking(block = block) }

/** [Thread.join] that an interrupt cannot end. The interrupt flag is set again afterwards. */
internal fun Thread.joinUninterruptibly() = uninterruptibly { join() }

/** [CountDownLatch.await] that an interrupt cannot end. The interrupt flag is set again afterwards. */
internal fun CountDownLatch.awaitUninterruptibly() = uninterruptibly { await() }

/** [CountDownLatch.await] with a timeout that an interrupt cannot end. False when the time ran out. */
internal fun CountDownLatch.awaitUninterruptibly(timeoutMs: Long): Boolean {
    val end = System.nanoTime() + timeoutMs * 1_000_000
    return uninterruptibly { await(maxOf(0L, end - System.nanoTime()), java.util.concurrent.TimeUnit.NANOSECONDS) }
}

/** Runs [wait] again after each interrupt, and sets the interrupt flag again once it has returned. */
private inline fun <T> uninterruptibly(wait: () -> T): T {
    var interrupted = Thread.interrupted()
    try {
        while (true) {
            try {
                return wait()
            } catch (e: InterruptedException) {
                interrupted = true
            }
        }
    } finally {
        if (interrupted) Thread.currentThread().interrupt()
    }
}
