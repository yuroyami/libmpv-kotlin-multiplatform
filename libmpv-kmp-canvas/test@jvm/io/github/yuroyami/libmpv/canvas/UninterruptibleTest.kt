package io.github.yuroyami.libmpv.canvas

import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred

/** The waits of a renderer close end when their work ends, not at an interrupt, and keep the interrupt (#80). */
class UninterruptibleTest {

    /** Runs [wait] on a thread that is interrupted at the start and again during the wait, while [finish] ends the work later. */
    private fun interruptedWait(finish: () -> Unit, wait: () -> Unit) {
        var failure: Throwable? = null
        var interruptKept = false
        val waiter = Thread {
            Thread.currentThread().interrupt()
            try {
                wait()
            } catch (t: Throwable) {
                failure = t
            }
            interruptKept = Thread.interrupted()
        }
        waiter.start()
        Thread.sleep(200)
        waiter.interrupt()
        Thread.sleep(200)
        finish()
        waiter.join(10_000)
        assertTrue(!waiter.isAlive, "the wait never ended")
        assertTrue(failure == null, "the wait ended with $failure")
        assertTrue(interruptKept, "the wait cleared the interrupt")
    }

    @Test
    fun runBlockingWaitsThroughAnInterrupt() {
        val done = CompletableDeferred<Unit>()
        interruptedWait(finish = { done.complete(Unit) }) {
            runBlockingUninterruptibly { done.await() }
            check(done.isCompleted)
        }
    }

    @Test
    fun aJoinWaitsThroughAnInterrupt() {
        val release = CountDownLatch(1)
        val worker = Thread { release.await() }.apply { start() }
        interruptedWait(finish = { release.countDown() }) {
            worker.joinUninterruptibly()
            check(!worker.isAlive)
        }
    }

    @Test
    fun aLatchWaitsThroughAnInterrupt() {
        val latch = CountDownLatch(1)
        interruptedWait(finish = { latch.countDown() }) {
            latch.awaitUninterruptibly()
            check(latch.count == 0L)
        }
    }
}
