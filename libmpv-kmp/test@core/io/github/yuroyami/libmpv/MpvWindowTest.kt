package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** The window reference belongs to the core, which every handle on it shares (#78). */
class MpvWindowTest {

    private fun start(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    /** The references that a test hands out and the ones it gets back, from any thread. */
    private class Refs {
        private val lock = SynchronizedObject()
        private val list = mutableListOf<Long>()
        fun release(ref: Long) { synchronized(lock) { list += ref } }
        val released: List<Long> get() = synchronized(lock) { list.toList() }
    }

    @Test
    fun aClientThatClosesLeavesTheWindowOfTheCore() {
        val mpv = start()
        val refs = Refs()
        try {
            val client = mpv.createClient("window")
            client.attachWindow("surface", "null", makeRef = { 42L }, releaseRef = refs::release).getOrThrow()
            client.close()
            assertEquals(emptyList(), refs.released, "the client released a reference that the core still uses")
            assertEquals(MpvResult.Ok(MpvNode.Int64(42)), mpv.getNode("wid"))
            assertEquals("surface", mpv.attachedWindow)
            mpv.detachWindow()
            assertEquals(listOf(42L), refs.released)
            assertNull(mpv.attachedWindow)
        } finally {
            mpv.close()
        }
        assertEquals(listOf(42L), refs.released, "close released the reference a second time")
    }

    @Test
    fun theCoreReleasesTheWindowOfAClosedClientWhenItCloses() {
        val mpv = start()
        val refs = Refs()
        val client = mpv.createClient("window")
        client.attachWindow("surface", "null", makeRef = { 7L }, releaseRef = refs::release).getOrThrow()
        client.close()
        mpv.close()
        assertEquals(listOf(7L), refs.released)
    }

    /** Two attaches that overlap: the second waits for the first, so neither reference is lost. */
    @Test
    fun overlappingAttachesReleaseEveryReference(): Unit = runBlocking {
        val mpv = start()
        val refs = Refs()
        try {
            val entered = CompletableDeferred<Unit>()
            val go = CompletableDeferred<Unit>()
            val first = async(Dispatchers.Default) {
                mpv.attachWindow("first", "null", makeRef = {
                    entered.complete(Unit)
                    runBlocking { go.await() }
                    1L
                }, releaseRef = refs::release)
            }
            withTimeout(10_000) { entered.await() }
            val second = async(Dispatchers.Default) { mpv.attachWindow("second", "null", makeRef = { 2L }, releaseRef = refs::release) }
            // Without one lock for the core, the second attach ends here, while the first one still makes its reference.
            withTimeoutOrNull(1_000) { second.join() }
            go.complete(Unit)
            withTimeout(10_000) { first.await().getOrThrow(); second.await().getOrThrow() }
            assertEquals(MpvResult.Ok(MpvNode.Int64(2)), mpv.getNode("wid"))
            assertEquals("second", mpv.attachedWindow)
            assertEquals(listOf(1L), refs.released)
            mpv.detachWindow()
            assertEquals(listOf(1L, 2L), refs.released)
        } finally {
            mpv.close()
        }
    }

    /** A detach that starts while an attach makes its reference runs after it, and releases that reference. */
    @Test
    fun aDetachWaitsForAnAttachInProgress(): Unit = runBlocking {
        val mpv = start()
        val refs = Refs()
        try {
            val entered = CompletableDeferred<Unit>()
            val go = CompletableDeferred<Unit>()
            val attach = async(Dispatchers.Default) {
                mpv.attachWindow("surface", "null", makeRef = {
                    entered.complete(Unit)
                    runBlocking { go.await() }
                    5L
                }, releaseRef = refs::release)
            }
            withTimeout(10_000) { entered.await() }
            val detach = async(Dispatchers.Default) { mpv.detachWindow() }
            withTimeoutOrNull(1_000) { detach.join() }
            go.complete(Unit)
            withTimeout(10_000) { attach.await().getOrThrow(); detach.await() }
            assertEquals(MpvResult.Ok(MpvNode.Int64(0)), mpv.getNode("wid"))
            assertNull(mpv.attachedWindow)
            assertEquals(listOf(5L), refs.released)
        } finally {
            mpv.close()
        }
    }

    /** The core closes while a client attaches: the reference is released once, after the core has ended. */
    @Test
    fun theCoreClosesWhileAClientAttaches(): Unit = runBlocking {
        val mpv = start()
        val refs = Refs()
        val client = mpv.createClient("window")
        val entered = CompletableDeferred<Unit>()
        val go = CompletableDeferred<Unit>()
        val attach = async(Dispatchers.Default) {
            client.attachWindow("surface", "null", makeRef = {
                entered.complete(Unit)
                runBlocking { go.await() }
                9L
            }, releaseRef = refs::release)
        }
        withTimeout(10_000) { entered.await() }
        val close = async(Dispatchers.Default) { mpv.close() }
        withTimeoutOrNull(500) { close.join() }
        go.complete(Unit)
        withTimeout(10_000) { attach.await(); close.await() }
        assertEquals(listOf(9L), refs.released)
        assertNull(mpv.attachedWindow)
    }
}
