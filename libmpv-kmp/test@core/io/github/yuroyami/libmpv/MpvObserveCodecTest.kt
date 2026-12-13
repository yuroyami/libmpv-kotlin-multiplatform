package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Null from observe means "unavailable" only. A value that does not decode is an error that names the property (#84). */
class MpvObserveCodecTest {

    private fun start(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow()
        setOption("ao", "null").getOrThrow()
        setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    @Test
    fun aRejectedValueEndsTheFlowWithAFormatErrorNamingTheProperty(): Unit = runBlocking {
        start().use { mpv ->
            // mpv sends pause as a flag, which the double codec rejects.
            val pauseAsDouble = MpvReadOnlyProperty("pause", MpvCodecs.Dbl)
            val e = assertFailsWith<MpvException> { withTimeout(10_000) { mpv.observe(pauseAsDouble).first() } }
            assertEquals(MpvError.PROPERTY_FORMAT, e.error)
            assertTrue("pause" in e.message.orEmpty(), "the error names the property: ${e.message}")
            // A read of the same property fails the same way.
            val read = mpv[pauseAsDouble] as MpvResult.Fail
            assertEquals(MpvError.PROPERTY_FORMAT, read.error)
            assertTrue("pause" in read.detail.orEmpty(), "the failure names the property: ${read.detail}")
        }
    }

    @Test
    fun anotherExceptionOfACustomCodecReachesTheCollector(): Unit = runBlocking {
        start().use { mpv ->
            val broken = MpvReadOnlyProperty("pause", MpvDecoder<Boolean> { throw IllegalStateException("codec bug") })
            val e = assertFailsWith<IllegalStateException> { withTimeout(10_000) { mpv.observe(broken).first() } }
            assertEquals("codec bug", e.message)
        }
    }

    @Test
    fun anUnavailablePropertyIsNullAndAValidOneDecodes(): Unit = runBlocking {
        start().use { mpv ->
            assertNull(withTimeout(10_000) { mpv.observe(MpvProperties.Duration).first() }, "no file, no duration")
            assertEquals(false, withTimeout(10_000) { mpv.observe(MpvProperties.Pause).first() })
        }
    }
}
