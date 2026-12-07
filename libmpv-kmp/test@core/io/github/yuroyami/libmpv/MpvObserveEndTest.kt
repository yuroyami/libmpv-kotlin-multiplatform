package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** Observation flows end when their handle closes or the core shuts down (#81). */
class MpvObserveEndTest {

    private fun start(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    /** A raw and a typed collector of [mpv], each running until its flow ends, after both have their first value. */
    private suspend fun CoroutineScope.collectors(mpv: Mpv): List<Job> {
        val raw = CompletableDeferred<Unit>()
        val typed = CompletableDeferred<Unit>()
        val jobs = listOf(
            launch(Dispatchers.Default) { mpv.observeNode("pause").collect { raw.complete(Unit) } },
            launch(Dispatchers.Default) { mpv.observe(MpvProperties.Pause).collect { typed.complete(Unit) } },
        )
        withTimeout(10_000) { raw.await(); typed.await() }
        return jobs
    }

    private suspend fun assertEnd(jobs: List<Job>, after: String) {
        val ended = withTimeoutOrNull(5_000) { jobs.joinAll() } != null
        if (!ended) jobs.forEach { it.cancel() }
        assertTrue(ended, "the observation flows still run after $after")
    }

    @Test
    fun observationsEndWhenTheCoreCloses(): Unit = runBlocking {
        val mpv = start()
        val jobs = collectors(mpv)
        mpv.close()
        assertEnd(jobs, "close")
    }

    @Test
    fun observationsEndWhenTheCoreQuits(): Unit = runBlocking {
        val mpv = start()
        try {
            val jobs = collectors(mpv)
            val attached = CompletableDeferred<Unit>()
            val shutdown = launch { mpv.events.onSubscription { attached.complete(Unit) }.first { it == MpvEvent.Shutdown } }
            attached.await()
            mpv.command("quit")
            withTimeout(10_000) { shutdown.join() }
            assertEnd(jobs, "a quit")
        } finally {
            mpv.close()
        }
    }

    @Test
    fun observationsOfAClientEndWhenTheClientCloses(): Unit = runBlocking {
        val mpv = start()
        try {
            val client = mpv.createClient("observer")
            val jobs = collectors(client)
            client.close()
            assertEnd(jobs, "the client closed")
            assertTrue(mpv[MpvProperties.Pause] is MpvResult.Ok, "the core still answers after its client closed")
        } finally {
            mpv.close()
        }
    }
}
