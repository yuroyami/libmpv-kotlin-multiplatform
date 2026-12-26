package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What a real core answers to the typed commands, through [Mpv.command] and [Mpv.commandAsync]. */
class MpvCommandResultTest {
    private fun core(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    @Test
    fun aTextResultIsAString(): Unit = runBlocking {
        core().use { mpv ->
            val sync: String = mpv.command(MpvCommands.expandText("\${volume}")).getOrThrow()
            assertEquals(sync, mpv.commandAsync(MpvCommands.expandText("\${volume}")).getOrThrow())
            assertTrue(sync.startsWith("100"), sync)
            assertEquals("", mpv.command(MpvCommands.expandText("")).getOrThrow())
            assertEquals("", mpv.expandText("").getOrThrow())
            assertEquals("\\{x", mpv.command(MpvCommands.escapeAss("{x")).getOrThrow())
        }
    }

    @Test
    fun aCommandWithoutAResultAnswersUnit(): Unit = runBlocking {
        core().use { mpv ->
            assertEquals(MpvResult.Ok(Unit), mpv.command(MpvCommands.set(MpvProperties.Speed, 2.0)))
            assertEquals(MpvResult.Ok(Unit), mpv.commandAsync(MpvCommands.set(MpvProperties.Speed, 1.0)))
        }
    }

    @Test
    fun loadFileAnswersThePlaylistEntry(): Unit = runBlocking {
        core().use { mpv ->
            val wav = writeTestFile("result.wav", SilentWav.bytes(seconds = 1))
            val first: Long = mpv.command(MpvCommands.loadFile(wav, LoadFileMode.Append)).getOrThrow()
            assertEquals(first + 1, mpv.commandAsync(MpvCommands.loadFile(wav, LoadFileMode.Append)).getOrThrow())
            assertEquals(2L, mpv[MpvProperties.PlaylistCount].getOrThrow())
            val list = writeTestFile("result.m3u", "#EXTM3U\n$wav\n$wav\n$wav\n".encodeToByteArray())
            assertEquals(MpvLoadedList(first + 2, 3), mpv.command(MpvCommands.loadList(list, LoadListMode.Append)).getOrThrow())
        }
    }

    @Test
    fun aRawCommandStillAnswersANode() {
        core().use { mpv ->
            assertEquals(MpvNode.Str("x"), mpv.command(MpvCommand.of("expand-text", "x")).getOrThrow())
            val untyped: MpvCommand = MpvCommands.expandText("x")
            assertEquals(MpvNode.Str("x"), mpv.command(untyped).getOrThrow())
        }
    }

    @Test
    fun anAnswerOfAnotherShapeNamesTheCommand(): Unit = runBlocking {
        core().use { mpv ->
            val wrong = MpvTypedCommand(MpvCommand.of("expand-text", "x"), MpvCodecs.Int64)
            for (result in listOf(mpv.command(wrong), mpv.commandAsync(wrong))) {
                val fail = assertIs<MpvResult.Fail>(result)
                assertEquals(MpvError.PROPERTY_FORMAT, fail.error)
                assertTrue("expand-text" in fail.detail.orEmpty(), fail.detail)
            }
        }
    }

    @Test
    fun anOverlayWithoutTextHasNoBounds() {
        core().use { mpv ->
            assertNull(mpv.command(MpvCommands.osdOverlay(1, OsdOverlayFormat.AssEvents, "", computeBounds = true)).getOrThrow())
        }
    }
}
