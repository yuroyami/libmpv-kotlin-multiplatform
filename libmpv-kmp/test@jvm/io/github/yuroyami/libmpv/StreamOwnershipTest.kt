package io.github.yuroyami.libmpv

import io.github.yuroyami.libmpv.stream.MpvStream
import io.github.yuroyami.libmpv.stream.MpvStreamProvider
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** A provider belongs to the core, whichever handle registered it (#82). */
class StreamOwnershipTest {

    private class Silence(private val wav: ByteArray) : MpvStreamProvider {
        override fun open(uri: String): MpvStream = object : MpvStream {
            var pos = 0
            override val isSeekable = true
            override fun read(into: ByteBuffer): Int {
                val n = minOf(into.remaining(), wav.size - pos)
                if (n <= 0) return 0
                into.put(wav, pos, n); pos += n; return n
            }
            override fun seek(offset: Long): Long { pos = offset.toInt().coerceIn(0, wav.size); return pos.toLong() }
            override fun size(): Long = wav.size.toLong()
            override fun close() {}
        }
    }

    private suspend fun playToTheEnd(mpv: Mpv, uri: String): Unit = coroutineScope {
        val attached = CompletableDeferred<Unit>()
        val ended = async { mpv.events.onSubscription { attached.complete(Unit) }.filterIsInstance<MpvEvent.EndFile>().first() }
        attached.await()
        mpv.command(MpvCommands.loadFile(uri)).getOrThrow()
        assertEquals(EndFileReason.Eof, withTimeout(10_000) { ended.await() }.reason)
    }

    /** Registered here, so that no local variable of the test keeps the provider alive. */
    private fun register(client: Mpv): WeakReference<MpvStreamProvider> {
        val provider = Silence(SilentWav.bytes(seconds = 1))
        client.addStreamProtocol("silence", provider).getOrThrow()
        return WeakReference(provider)
    }

    @Test
    fun aProviderOfAClosedClientServesTheCoreAndIsReleasedWithIt(): Unit = runBlocking {
        val mpv = createTestCore().apply {
            setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("idle", "yes").getOrThrow()
            initialize().getOrThrow()
        }
        val client = mpv.createClient("streams")
        val provider = register(client)
        client.close()
        try {
            playToTheEnd(mpv, "silence://one")
            playToTheEnd(mpv, "silence://two")
        } finally {
            mpv.close()
        }
        // The native side held the provider through a global reference until the core ended.
        repeat(50) {
            if (provider.get() == null) return@runBlocking
            System.gc()
            Thread.sleep(20)
        }
        assertNull(provider.get(), "the core ended, but its provider is still held")
    }
}
