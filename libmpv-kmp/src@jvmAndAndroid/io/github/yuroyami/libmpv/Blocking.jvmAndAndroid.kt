package io.github.yuroyami.libmpv

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

internal actual fun <T> runBlockingUninterruptibly(block: suspend CoroutineScope.() -> T): T {
    var interrupted = Thread.interrupted()
    try {
        while (true) {
            try {
                return runBlocking(block = block)
            } catch (e: InterruptedException) {
                // runBlocking gave up on the wait. The wait is not over, so start it again.
                interrupted = true
            }
        }
    } finally {
        if (interrupted) Thread.currentThread().interrupt()
    }
}
