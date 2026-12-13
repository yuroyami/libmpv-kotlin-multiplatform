package io.github.yuroyami.libmpv.view

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The worker of MpvSurfaceClient: calls stay in order, and a stuck call cannot hold the caller (#196). */
class SurfaceCallsTest {
    private val errors = Collections.synchronizedList(ArrayList<Throwable>())
    private val calls = SurfaceCalls("test-surface") { errors += it }

    @Test
    fun postedCallsRunInOrderBeforeAWaitedOne() {
        val order = Collections.synchronizedList(ArrayList<Int>())
        repeat(20) { i -> calls.post { order += i } }
        assertTrue(calls.runWithin(5_000) { order += 20 })
        assertEquals((0..20).toList(), order)
    }

    @Test
    fun aStuckCallLetsTheWaitEndOnTime() {
        val release = CountDownLatch(1)
        calls.post { release.await() }
        val start = System.nanoTime()
        val ran = CountDownLatch(1)
        assertFalse(calls.runWithin(200) { ran.countDown() }, "the wait reports that the core did not answer")
        val waitedMs = (System.nanoTime() - start) / 1_000_000
        assertTrue(waitedMs in 150..2_000, "waited $waitedMs ms")
        // The call still runs once the core answers again.
        release.countDown()
        assertTrue(ran.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun aPostedFailureGoesToTheHandlerAndTheWorkerGoesOn() {
        calls.post { throw IllegalStateException("posted") }
        assertTrue(calls.runWithin(5_000) {})
        assertEquals("posted", errors.single().message)
    }

    @Test
    fun aWaitedFailureReachesTheCaller() {
        val e = assertFailsWith<IllegalArgumentException> { calls.runWithin(5_000) { throw IllegalArgumentException("waited") } }
        assertEquals("waited", e.message)
    }
}
