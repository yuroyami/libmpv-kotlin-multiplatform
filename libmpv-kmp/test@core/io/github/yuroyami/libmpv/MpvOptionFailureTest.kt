package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Options that mpv rejects come back as a [MpvResult.Fail], and the core still starts and closes (#89). */
class MpvOptionFailureTest {

    @Test
    fun rejectedOptionsGiveAFailAndTheCoreStillStarts() {
        val mpv = createTestCore()
        try {
            assertEquals(MpvResult.Fail(MpvError.OPTION_NOT_FOUND, "no-such-option=x"), mpv.setOption("no-such-option", "x"))
            val badValue = mpv.setOption("volume", "loud")
            assertTrue(
                badValue is MpvResult.Fail && badValue.error in setOf(MpvError.OPTION_FORMAT, MpvError.OPTION_ERROR),
                "a bad value gave $badValue",
            )
            assertEquals(MpvResult.Ok(Unit), mpv.setOption("vo", "null"))
            assertEquals(MpvResult.Ok(Unit), mpv.setOption("ao", "null"))
            assertEquals(MpvResult.Ok(Unit), mpv.initialize())
            assertEquals(MpvResult.Ok(100.0), mpv[MpvProperties.Volume], "the rejected value did not reach the core")
        } finally {
            mpv.close()
        }
        assertFailsWith<IllegalStateException> { mpv.setOption("vo", "null") }
    }
}
