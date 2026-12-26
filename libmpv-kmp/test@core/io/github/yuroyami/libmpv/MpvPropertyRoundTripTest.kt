package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Values other than the defaults, written and read back, with a video loaded. */
class MpvPropertyRoundTripTest {
    private suspend fun withVideo(block: (Mpv) -> Unit): Unit = kotlinx.coroutines.coroutineScope {
        val mpv = startPinnedCore() ?: return@coroutineScope
        mpv.use {
            val clip = writeTestFile("roundtrip.y4m", ColourClip.bytes(frames = 20))
            mpv[MpvProperties.Pause] = true
            val attached = CompletableDeferred<Unit>()
            val shown = async { mpv.events.onSubscription { attached.complete(Unit) }.first { it == MpvEvent.PlaybackRestart } }
            attached.await()
            mpv.command(MpvCommands.loadFile(clip)).getOrThrow()
            withTimeout(20_000) { shown.await() }
            block(mpv)
        }
    }

    private fun <T> Mpv.roundTrip(key: MpvProperty<T>, vararg values: T) {
        val before = get(key).getOrThrow()
        for (value in values) {
            set(key, value).getOrThrow()
            assertEquals(value, get(key).getOrThrow(), key.name)
        }
        set(key, before).getOrThrow()
        assertEquals(before, get(key).getOrThrow(), "${key.name} restored")
    }

    @Test
    fun writtenValuesReadBack(): Unit = runBlocking {
        withVideo { mpv ->
            mpv.roundTrip(MpvProperties.Pause, false, true)
            mpv.roundTrip(MpvProperties.Speed, 1.5)
            mpv.roundTrip(MpvProperties.Volume, 42.0)
            mpv.roundTrip(MpvProperties.Brightness, -20.0)
            mpv.roundTrip(MpvProperties.KeepOpen, *KeepOpenMode.entries.toTypedArray())
            mpv.roundTrip(MpvProperties.Scale, Scaler.entries.first { it.mpvName == "ewa_lanczos" })
            mpv.roundTrip(MpvProperties.Cscale, Scaler.entries.first { it.mpvName == "bilinear" }, null)
            mpv.roundTrip(MpvProperties.LoopFile, LoopCount.Inf, LoopCount.Times(3), LoopCount.No)
            mpv.roundTrip(MpvProperties.LoopPlaylist, LoopCount.Force, LoopCount.Times(2))
            mpv.roundTrip(MpvProperties.AbLoopA, AbLoopPoint.At(0.5), AbLoopPoint.No)
            mpv.roundTrip(MpvProperties.VideoAspectOverride, AspectOverride.Ratio(2.0), AspectOverride.Original)
            mpv.roundTrip(MpvProperties.VideoRotate, VideoRotation.Degrees(90), VideoRotation.No)
            mpv.roundTrip(MpvProperties.SubFilePaths, listOf("a", "b:c"), emptyList())
            mpv.roundTrip(MpvProperties.HttpHeaderFields, listOf("X-One: 1,2", "X-Two: é"))
        }
    }

    @Test
    fun aVideoReportsItsShape(): Unit = runBlocking {
        withVideo { mpv ->
            assertEquals(64L, mpv[MpvProperties.Width].getOrThrow())
            assertEquals(5.0, mpv[MpvProperties.ContainerFps].getOrThrow())
            val params = mpv[MpvProperties.VideoParams].getOrThrow()
            assertEquals(64 to 48, params.width to params.height)
            assertEquals("yuv444p", params.pixelformat)
            assertTrue(mpv[MpvProperties.TrackList].getOrThrow().single().selected)
            assertEquals("no", mpv[MpvProperties.HwdecCurrent].getOrThrow())
            assertTrue(mpv[MpvProperties.VideoFrameInfo] is MpvResult.Ok)
        }
    }
}
