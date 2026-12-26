package io.github.yuroyami.libmpv.view

import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.getOrThrow

/**
 * A clip of one colour as uncompressed YUV 4:4:4 in Y4M, which the builds read without lavfi.
 * Y 100, Cb 180, Cr 98 is [ARGB] in limited-range BT.601.
 */
internal object TestClip {
    const val ARGB: Int = 0xFF3366CC.toInt()

    fun bytes(width: Int = 64, height: Int = 48, frames: Int = 3, fps: Int = 5): ByteArray {
        val header = "YUV4MPEG2 W$width H$height F$fps:1 Ip A1:1 C444\n".encodeToByteArray()
        val pixels = width * height
        val frame = "FRAME\n".encodeToByteArray() + ByteArray(pixels) { 100 } + ByteArray(pixels) { 180.toByte() } + ByteArray(pixels) { 98 }
        val out = ByteArray(header.size + frame.size * frames)
        header.copyInto(out)
        for (i in 0 until frames) frame.copyInto(out, header.size + i * frame.size)
        return out
    }

    /** True when each channel of [actual] is within a few steps of [expected]: the colour goes through YUV and back. */
    fun near(expected: Int, actual: Int): Boolean = intArrayOf(24, 16, 8, 0).all { shift ->
        kotlin.math.abs(((expected ushr shift) and 0xFF) - ((actual ushr shift) and 0xFF)) <= 6
    }
}

/** Writes [bytes] to a file named [name] in a temporary folder and answers its path. */
internal expect fun writeTestFile(name: String, bytes: ByteArray): String

/** A started core without sound that plays the clip in a loop. */
internal fun playingCore(): Mpv = Mpv.create().apply {
    setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("loop-file", "inf").getOrThrow()
    initialize().getOrThrow()
    command(MpvCommands.loadFile(writeTestFile("view.y4m", TestClip.bytes(frames = 10, fps = 25)))).getOrThrow()
}
