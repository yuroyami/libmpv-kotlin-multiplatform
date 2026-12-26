package io.github.yuroyami.libmpv

import io.github.yuroyami.libmpv.stream.MpvStream
import io.github.yuroyami.libmpv.stream.MpvStreamBuffer
import io.github.yuroyami.libmpv.stream.MpvStreamProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Kotlin stream providers on every platform that runs a real core: the callbacks of mpv's stream_cb.h. */
class StreamProviderTest {
    private open class ByteStream(private val bytes: ByteArray) : MpvStream {
        private var pos = 0
        override val isSeekable: Boolean = true
        override fun read(into: MpvStreamBuffer): Int {
            val n = minOf(into.remaining(), bytes.size - pos)
            if (n <= 0) return 0
            into.put(bytes, pos, n)
            pos += n
            return n
        }
        override fun seek(offset: Long): Long { pos = offset.toInt().coerceIn(0, bytes.size); return pos.toLong() }
        override fun size(): Long = bytes.size.toLong()
        override fun close() {}
    }

    private class Provider(private val make: (String) -> MpvStream?) : MpvStreamProvider {
        override fun open(uri: String): MpvStream? = make(uri)
    }

    private val wav = SilentWav.bytes(seconds = 1)

    private fun start(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    /** Plays [uri] and answers how it ended. events has no replay, so the collector is attached before the command. */
    private suspend fun play(mpv: Mpv, uri: String): EndFileReason = coroutineScope {
        val attached = CompletableDeferred<Unit>()
        val ended = async { mpv.events.onSubscription { attached.complete(Unit) }.filterIsInstance<MpvEvent.EndFile>().first() }
        attached.await()
        mpv.command(MpvCommands.loadFile(uri)).getOrThrow()
        withTimeout(10_000) { ended.await() }.reason
    }

    @Test
    fun aStreamPlaysToTheEndAndIsClosed(): Unit = runBlocking {
        val closed = atomic(0)
        val uris = atomic("")
        start().use { mpv ->
            mpv.addStreamProtocol("silence", Provider { uri ->
                uris.value = uri
                object : ByteStream(wav) { override fun close() { closed.incrementAndGet() } }
            }).getOrThrow()
            assertEquals(EndFileReason.Eof, play(mpv, "silence://één/سلام"))
        }
        assertEquals("silence://één/سلام", uris.value)
        assertEquals(1, closed.value)
    }

    @Test
    fun aStreamThatCannotSeekPlaysToTheEnd(): Unit = runBlocking {
        start().use { mpv ->
            mpv.addStreamProtocol("live", Provider {
                object : ByteStream(wav) {
                    override val isSeekable: Boolean = false
                    override fun size(): Long = -1
                }
            }).getOrThrow()
            assertEquals(EndFileReason.Eof, play(mpv, "live://one"))
        }
    }

    @Test
    fun aNullStreamAndAnExceptionEndTheFileWithAnError(): Unit = runBlocking {
        start().use { mpv ->
            mpv.addStreamProtocol("none", Provider { null }).getOrThrow()
            mpv.addStreamProtocol("throws", Provider { throw IllegalStateException("open") }).getOrThrow()
            mpv.addStreamProtocol("broken", Provider {
                object : ByteStream(wav) { override fun read(into: MpvStreamBuffer): Int = throw IllegalStateException("read") }
            }).getOrThrow()
            for (uri in listOf("none://a", "throws://a", "broken://a")) assertEquals(EndFileReason.Error, play(mpv, uri), uri)
        }
    }

    @Test
    fun aProtocolIsRegisteredOnce(): Unit = runBlocking {
        start().use { mpv ->
            mpv.addStreamProtocol("silence", Provider { ByteStream(wav) }).getOrThrow()
            assertTrue(mpv.addStreamProtocol("silence", Provider { null }) is MpvResult.Fail)
            assertEquals(EndFileReason.Eof, play(mpv, "silence://one"))
        }
    }

    @Test
    fun aProviderOfAClosedClientStillServesTheCore(): Unit = runBlocking {
        start().use { mpv ->
            val client = mpv.createClient("streams")
            client.addStreamProtocol("silence", Provider { ByteStream(wav) }).getOrThrow()
            client.close()
            assertEquals(EndFileReason.Eof, play(mpv, "silence://one"))
            assertEquals(EndFileReason.Eof, play(mpv, "silence://two"))
        }
    }
}
