package io.github.yuroyami.libmpv

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

class FlowWatchTest {
    @Test
    fun aValueSentRightAfterTheCallArrives() = runBlocking {
        val source = MutableSharedFlow<Int>(extraBufferCapacity = 4)
        val seen = Channel<Int>(Channel.UNLIMITED)
        val watch = source.watch(onEach = { seen.trySend(it) }, onEnd = {})
        source.tryEmit(1)
        assertEquals(1, withTimeout(10.seconds) { seen.receive() })
        watch.close()
        withTimeout(10.seconds) { while (source.subscriptionCount.value > 0) kotlinx.coroutines.delay(10) }
    }

    @Test
    fun theEndAndAFailureReachTheCaller() = runBlocking {
        val ends = Channel<Throwable?>(Channel.UNLIMITED)
        flow { emit(1) }.watch(onEach = {}, onEnd = { ends.trySend(it) })
        assertNull(withTimeout(10.seconds) { ends.receive() })
        flow<Int> { error("broken") }.watch(onEach = {}, onEnd = { ends.trySend(it) })
        assertEquals("broken", withTimeout(10.seconds) { ends.receive() }?.message)
    }
}
