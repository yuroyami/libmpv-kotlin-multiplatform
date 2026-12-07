package io.github.yuroyami.libmpv.canvas

import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.getOrThrow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A core that closes on an interrupted thread still stops its pixel renderer, and the thread keeps its interrupt (#80). */
class InterruptedRendererCloseTest {

    private fun renderThreads(): Set<Thread> = Thread.getAllStackTraces().keys.filter { it.name.startsWith("mpv-kmp-render") && it.isAlive }.toSet()

    @Test
    fun anInterruptedCloseStopsThePixelRenderer() {
        val before = renderThreads()
        val mpv = Mpv.create().apply {
            setOption("vo", "null").getOrThrow()
            setOption("ao", "null").getOrThrow()
            setOption("idle", "yes").getOrThrow()
            initialize().getOrThrow()
        }
        MpvRenderer(mpv)
        val ours = renderThreads() - before
        assertEquals(1, ours.size, "the renderer starts one render thread")
        Thread.currentThread().interrupt()
        try {
            mpv.close()
        } finally {
            assertTrue(Thread.interrupted(), "close cleared the interrupt of its caller")
        }
        ours.forEach { it.join(10_000) }
        assertTrue(ours.none { it.isAlive }, "the render thread still runs after the core closed")
    }
}
