@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class, kotlin.native.runtime.NativeRuntimeApi::class)

package io.github.yuroyami.libmpv

import io.github.yuroyami.libmpv.stream.MpvStream
import io.github.yuroyami.libmpv.stream.MpvStreamProvider
import kotlin.native.ref.WeakReference
import kotlin.native.runtime.GC
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Who holds a stream provider on Kotlin/Native: the core, until it closes. The JVM has the same test in StreamOwnershipTest. */
class NativeStreamOwnershipTest {
    private class Provider : MpvStreamProvider {
        override fun open(uri: String): MpvStream? = null
    }

    private fun register(mpv: Mpv): WeakReference<Provider> {
        val provider = Provider()
        mpv.addStreamProtocol("owned", provider).getOrThrow()
        return WeakReference(provider)
    }

    /** In a function of its own, so no frame of the test still holds the provider. */
    private fun isAlive(provider: WeakReference<Provider>): Boolean {
        GC.collect()
        return provider.value != null
    }

    @Test
    fun aCoreHoldsItsProviderUntilItCloses() {
        val mpv = createTestCore().apply { setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); initialize().getOrThrow() }
        val provider = register(mpv)
        assertTrue(isAlive(provider))
        mpv.close()
        assertFalse(isAlive(provider))
    }
}
