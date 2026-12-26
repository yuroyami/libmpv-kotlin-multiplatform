package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** A core with no video options keeps the video of a file that opens before its surface exists. */
class FileBeforeSurfaceTest {
    /** One second of grey video as a Y4M file. */
    private fun clip(): String {
        val frame = "FRAME\n".encodeToByteArray() + ByteArray(16 * 16 * 3 / 2) { 0x80.toByte() }
        val file = kotlin.io.path.createTempFile("before-surface", ".y4m").toFile().apply { deleteOnExit() }
        file.writeBytes("YUV4MPEG2 W16 H16 F25:1 Ip A1:1 C420jpeg\n".encodeToByteArray())
        repeat(25) { file.appendBytes(frame) }
        return file.path
    }

    @Test
    fun theVideoTrackWaitsForTheSurface(): Unit = runBlocking {
        Mpv.create().use { mpv ->
            mpv.setOption("ao", "null").getOrThrow()
            mpv.setOption("loop-file", "inf").getOrThrow()
            mpv.initialize().getOrThrow()
            mpv.command(MpvCommands.loadFile(clip())).getOrThrow()
            withTimeout(20_000) { mpv.playback.first { (it.positionSeconds ?: 0.0) > 0.0 } }
            assertEquals("1", mpv.getString("current-tracks/video/id"))
            MpvRenderContext.createSoftware(mpv).use { context ->
                val end = System.nanoTime() + 20_000_000_000
                while (!context.waitForFrame(timeoutMillis = 100)) assertTrue(System.nanoTime() < end, "no frame reached the surface")
                context.skipFrame()
            }
        }
    }
}
