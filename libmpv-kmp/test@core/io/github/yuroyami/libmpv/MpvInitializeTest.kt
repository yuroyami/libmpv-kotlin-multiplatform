package io.github.yuroyami.libmpv

import io.github.yuroyami.libmpv.jni.MpvNative
import io.github.yuroyami.libmpv.jni.MpvNativeApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** One core starts once, also when two threads call initialize at the same time (#79). */
@OptIn(MpvNativeApi::class)
class MpvInitializeTest {

    private fun core(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        setOption("idle", "yes").getOrThrow()
    }

    @Test
    fun twoInitializeCallsAtOnceStartTheCoreOnce(): Unit = runBlocking {
        val mpv = core()
        val calls = atomic(0)
        val entered = CompletableDeferred<Unit>()
        val go = CompletableDeferred<Unit>()
        mpv.initializeNative = { h ->
            if (calls.incrementAndGet() == 1) {
                entered.complete(Unit)
                runBlocking { go.await() }
                MpvNative.initialize(h)
            } else {
                // A second mpv_initialize on one core trips an assertion in mpv and ends the process.
                MpvError.INVALID_PARAMETER.code
            }
        }
        try {
            val first = async(Dispatchers.Default) { runCatching { mpv.initialize() } }
            withTimeout(10_000) { entered.await() }
            val second = async(Dispatchers.Default) { runCatching { mpv.initialize() } }
            withTimeoutOrNull(1_000) { second.join() }
            go.complete(Unit)
            val results = withTimeout(10_000) { listOf(first.await(), second.await()) }
            assertEquals(1, calls.value, "mpv_initialize ran more than once")
            assertEquals(MpvResult.Ok(Unit), results[0].getOrThrow())
            assertTrue(results[1].exceptionOrNull() is IllegalStateException, "the second call gave ${results[1]}")
            assertTrue(mpv.isInitialized)
            assertTrue(mpv.getString("mpv-version")!!.startsWith("mpv "))
        } finally {
            mpv.close()
        }
    }

    /** mpv can mark the core started before it fails, so a second try would trip the same assertion. */
    @Test
    fun aFailedInitializeCannotBeRetriedAndTheCoreStillCloses() {
        val mpv = core()
        mpv.initializeNative = { MpvError.INVALID_PARAMETER.code }
        try {
            assertEquals(MpvResult.Fail(MpvError.INVALID_PARAMETER), mpv.initialize())
            mpv.initializeNative = MpvNative::initialize
            assertFailsWith<IllegalStateException> { mpv.initialize() }
            assertTrue(!mpv.isInitialized)
        } finally {
            mpv.close()
        }
        assertTrue(mpv.isClosed)
    }

    /** A close that starts while the core starts waits for it, then ends the core and its event thread. */
    @Test
    fun aCloseDuringInitializeEndsTheCore(): Unit = runBlocking {
        val mpv = core()
        val entered = CompletableDeferred<Unit>()
        val go = CompletableDeferred<Unit>()
        mpv.initializeNative = { h ->
            entered.complete(Unit)
            runBlocking { go.await() }
            MpvNative.initialize(h)
        }
        val init = async(Dispatchers.Default) { mpv.initialize() }
        withTimeout(10_000) { entered.await() }
        val close = async(Dispatchers.Default) { mpv.close() }
        withTimeoutOrNull(500) { close.join() }
        go.complete(Unit)
        withTimeout(10_000) {
            assertEquals(MpvResult.Ok(Unit), init.await())
            close.await()
        }
        assertTrue(mpv.isClosed)
        assertFailsWith<IllegalStateException> { mpv.getString("mpv-version") }
    }
}
