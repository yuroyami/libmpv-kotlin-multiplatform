import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.getOrThrow
import kotlin.time.TimeSource

/** Plays a tenth of a second of silence to a null output and answers the version of mpv. */
fun playSilence(): String = Mpv.create().use { mpv ->
    mpv.setOption("ao", "null").getOrThrow()
    mpv.setOption("keep-open", "yes").getOrThrow()
    mpv.setOption("idle", "yes").getOrThrow()
    mpv.initialize().getOrThrow()
    // A WAV file as a hex URL: 8 kHz, mono, 8 bits, 800 samples.
    val header = "524946464403000057415645666d74201000000001000100401f0000401f000001000800" + "6461746120030000"
    mpv.command(MpvCommands.loadFile("hex://" + header + "80".repeat(800))).getOrThrow()
    val start = TimeSource.Monotonic.markNow()
    while (mpv.getString("eof-reached") != "yes") {
        check(start.elapsedNow().inWholeSeconds < 20) { "the clip did not end: ${mpv.playback.value}" }
    }
    checkNotNull(mpv.getString("mpv-version"))
}

fun main() = println("played with ${playSilence()}")
