package io.github.yuroyami.libmpv

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** VideoToolbox decodes H.264 and hands the frames back in system memory. */
class VideoToolboxTest {
    @Test
    fun anH264FileDecodesOnTheHardware(): Unit = runBlocking {
        val mpv = startPinnedCore() ?: return@runBlocking
        mpv.use {
            mpv.set(MpvProperties.Hwdec, HwdecMode("videotoolbox-copy")).getOrThrow()
            mpv.set(MpvProperties.KeepOpen, KeepOpenMode.Yes).getOrThrow()
            val attached = CompletableDeferred<Unit>()
            val shown = async { mpv.events.onSubscription { attached.complete(Unit) }.first { it == MpvEvent.PlaybackRestart } }
            attached.await()
            mpv.command(MpvCommands.loadFile(writeTestFile("h264.mp4", Base64.decode(H264_MP4)))).getOrThrow()
            // The first decode on a simulator that just started took over a minute on a CI runner.
            withTimeout(180_000) { shown.await() }
            assertEquals("h264", mpv[MpvProperties.CurrentTrackVideo].getOrThrow()?.codec)
            val current = mpv[MpvProperties.HwdecCurrent].getOrThrow()
            if (current == "no") {
                println("skipped: this machine has no VideoToolbox decoder for H.264")
                return@use
            }
            assertEquals("videotoolbox-copy", current)
            assertEquals(320 to 240, mpv[MpvProperties.VideoParams].getOrThrow().let { it.width to it.height })
        }
    }

    // Ten frames of one colour, 320x240, made with ffmpeg and libx264.
    private val H264_MP4 =
        "AAAAIGZ0eXBpc29tAAACAGlzb21pc28yYXZjMW1wNDEAAAOtbW9vdgAAAGxtdmhkAAAAAAAAAAAAAAAAAAAD6AAAA+gAAQAAAQAAAAAAAAAAAA" +
        "AAAAEAAAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAgAAAtd0cmFrAAAAXHRraGQA" +
        "AAADAAAAAAAAAAAAAAABAAAAAAAAA+gAAAAAAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAABAAAAAAUAAAADwAA" +
        "AAAAAkZWR0cwAAABxlbHN0AAAAAAAAAAEAAAPoAAAIAAABAAAAAAJPbWRpYQAAACBtZGhkAAAAAAAAAAAAAAAAAAAoAAAAKABVxAAAAAAALWhk" +
        "bHIAAAAAAAAAAHZpZGUAAAAAAAAAAAAAAABWaWRlb0hhbmRsZXIAAAAB+m1pbmYAAAAUdm1oZAAAAAEAAAAAAAAAAAAAACRkaW5mAAAAHGRyZW" +
        "YAAAAAAAAAAQAAAAx1cmwgAAAAAQAAAbpzdGJsAAAAunN0c2QAAAAAAAAAAQAAAKphdmMxAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAUAA8ABI" +
        "AAAASAAAAAAAAAABFUxhdmM2My4yNC4xMDAgbGlieDI2NAAAAAAAAAAAAAAAGP//AAAAMGF2Y0MBTUAM/+EAGGdNQAzsoKD9gIgAAAMACAAAAw" +
        "CgeKFMsAEABWjr48sgAAAAEHBhc3AAAAABAAAAAQAAABRidHJ0AAAAAAAABtgAAAAAAAAAGHN0dHMAAAAAAAAAAQAAAAoAAAQAAAAAFHN0c3MA" +
        "AAAAAAAAAQAAAAEAAABgY3R0cwAAAAAAAAAKAAAAAQAACAAAAAABAAAUAAAAAAEAAAgAAAAAAQAAAAAAAAABAAAEAAAAAAEAABQAAAAAAQAACA" +
        "AAAAABAAAAAAAAAAEAAAQAAAAAAQAACAAAAAAcc3RzYwAAAAAAAAABAAAAAQAAAAoAAAABAAAAPHN0c3oAAAAAAAAAAAAAAAoAAABGAAAAEQAA" +
        "AA4AAAAOAAAADgAAABcAAAAQAAAADgAAAA4AAAAXAAAAFHN0Y28AAAAAAAAAAQAAA90AAABidWR0YQAAAFptZXRhAAAAAAAAACFoZGxyAAAAAA" +
        "AAAABtZGlyYXBwbAAAAAAAAAAAAAAAAC1pbHN0AAAAJal0b28AAAAdZGF0YQAAAAEAAAAATGF2ZjYzLjE2LjEwMAAAAAhmcmVlAAAA421kYXQA" +
        "AABCZYiEABH//ufj/ApnYB8TOMY/lr1tdyoujXh1cYhTyC6Mxkf19QAF7xKsX1bfTg8l/gUUAABCgiEzWymSzeLCSczhAAAADUGaJGxBD/6qVQ" +
        "AAHLAAAAAKQZ5CeId/AAA34QAAAAoBnmF0Q38AAFBAAAAACgGeY2pDfwAAUEEAAAATQZpoSahBaJlMCHf//qmWAABvwQAAAAxBnoZFESw7/wAA" +
        "N+EAAAAKAZ6ldEN/AABQQQAAAAoBnqdqQ38AAFBAAAAAE0GaqUmoQWyZTAhv//6nhAAA3oA="
}
