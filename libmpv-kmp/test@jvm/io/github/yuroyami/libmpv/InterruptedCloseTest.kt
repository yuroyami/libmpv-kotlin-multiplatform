package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** An interrupt cannot stop a close halfway, and the thread keeps its interrupt (#80). */
class InterruptedCloseTest {

    private fun start(): Mpv = Mpv.create().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    /** The event thread of [mpv], found through an event that it delivers. */
    private fun eventThread(mpv: Mpv): Thread = runBlocking {
        val thread = CompletableDeferred<Thread>()
        mpv.addEventListener { if (it is MpvEvent.ClientMessage) thread.complete(Thread.currentThread()) }
        mpv.command("script-message", "find-the-event-thread").getOrThrow()
        withTimeout(10_000) { thread.await() }
    }

    @Test
    fun closeFromAnInterruptedThreadEndsTheCore() {
        val mpv = start()
        val events = eventThread(mpv)
        Thread.currentThread().interrupt()
        try {
            mpv.close()
        } finally {
            assertTrue(Thread.interrupted(), "close cleared the interrupt of its caller")
        }
        events.join(10_000)
        assertFalse(events.isAlive, "the event thread still runs, so the core was not destroyed")
        assertTrue(mpv.isClosed)
        // A second close finds nothing left to do.
        mpv.close()
    }

    /** A thread that is interrupted while close waits for the event thread still finishes the close. */
    @Test
    fun anInterruptDuringTheWaitDoesNotStopTheClose() {
        val mpv = start()
        val events = eventThread(mpv)
        val release = CompletableDeferred<Unit>()
        // Holds the event thread, so close has to wait for it.
        mpv.addEventListener { if (it is MpvEvent.ClientMessage && it.args.firstOrNull() == "hold") runBlocking { release.await() } }
        mpv.command("script-message", "hold").getOrThrow()
        var failure: Throwable? = null
        var interruptKept = false
        val closer = Thread {
            try {
                mpv.close()
            } catch (t: Throwable) {
                failure = t
            }
            interruptKept = Thread.interrupted()
        }
        closer.start()
        // close is now waiting for the held event thread, or about to.
        Thread.sleep(300)
        closer.interrupt()
        Thread.sleep(300)
        release.complete(Unit)
        closer.join(15_000)
        assertFalse(closer.isAlive, "close never returned")
        assertTrue(failure == null, "close failed with $failure")
        assertTrue(interruptKept, "close cleared the interrupt of its caller")
        events.join(10_000)
        assertFalse(events.isAlive, "the event thread still runs, so the core was not destroyed")
    }
}
