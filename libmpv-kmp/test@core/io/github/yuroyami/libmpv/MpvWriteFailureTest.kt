package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.runBlocking

/** A failed write names the property or option it was for, so a caller can tell failures apart and recover (#86). */
class MpvWriteFailureTest {

    private fun start(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    @Test
    fun aWriteToAnUnknownPropertyNamesIt() {
        start().use { mpv ->
            val unknown = MpvRuntimeProperty("not-a-property", MpvCodecs.Dbl)
            assertEquals(MpvResult.Fail(MpvError.PROPERTY_NOT_FOUND, "not-a-property"), mpv.set(unknown, 1.0))
            assertEquals(MpvResult.Fail(MpvError.PROPERTY_NOT_FOUND, "not-a-property"), mpv.setNode("not-a-property", MpvNode.Dbl(1.0)))
            assertEquals(MpvResult.Fail(MpvError.PROPERTY_NOT_FOUND, "not-a-property"), mpv.setString("not-a-property", "1"))
            // mpv runs a delete as the `del` command, so it fails with COMMAND.
            assertEquals(MpvResult.Fail(MpvError.COMMAND, "not-a-property"), mpv.delete("not-a-property"))
            assertEquals(MpvResult.Fail(MpvError.PROPERTY_NOT_FOUND, "not-a-property"), runBlocking { mpv.setAsync(unknown, 1.0) })
        }
    }

    @Test
    fun aRejectedValueNamesThePropertyAndTheCallerRecovers() {
        start().use { mpv ->
            val rejected = mpv.set(MpvProperties.Volume, -5.0)
            assertIs<MpvResult.Fail>(rejected)
            assertEquals("volume", rejected.detail)
            var fallback: MpvResult<Unit>? = null
            rejected.onFail { fallback = mpv.set(MpvProperties.Volume, 50.0) }
            assertEquals(MpvResult.Ok(Unit), fallback)
            assertEquals(MpvResult.Ok(50.0), mpv[MpvProperties.Volume])
        }
    }

    @Test
    fun aRejectedOptionNamesTheOptionAndTheValue() {
        createTestCore().use { mpv ->
            val text = mpv.setOption("volume", "loud")
            assertIs<MpvResult.Fail>(text)
            assertEquals("volume=loud", text.detail)
            assertEquals(MpvResult.Fail(MpvError.OPTION_NOT_FOUND, "no-such-option=x"), mpv.setOption("no-such-option", "x"))
            val typed = mpv.setOption(MpvProperties.Volume, -5.0)
            assertIs<MpvResult.Fail>(typed)
            assertEquals("volume", typed.detail)
        }
    }
}
