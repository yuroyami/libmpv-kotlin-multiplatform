package io.github.yuroyami.libmpv.view

import io.github.yuroyami.libmpv.HwdecMode
import io.github.yuroyami.libmpv.MpvError
import io.github.yuroyami.libmpv.MpvException
import io.github.yuroyami.libmpv.MpvResult
import io.github.yuroyami.libmpv.VideoOutput
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MpvOptionsTest {
    /** Records every option; refuses the names in [refuse], as mpv does with an unknown one. */
    private class Recorder(private val refuse: Set<String> = emptySet()) : MpvOptions.OptionSink {
        val set = linkedMapOf<String, String>()
        override fun option(name: String, value: String): MpvResult.Fail? {
            if (name in refuse) return MpvResult.Fail(MpvError.OPTION_NOT_FOUND, "$name=$value")
            set[name] = value
            return null
        }
    }

    @Test
    fun theDefaultsSendOnlyWhatDiffersFromMpv() {
        val sink = Recorder()
        MpvOptions().applyTo(sink)
        assertEquals(
            mapOf(
                "config" to "no", "vo" to "null", "gpu-context" to "android", "opengl-es" to "yes", "hwdec" to "auto",
                "hwdec-codecs" to "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1", "ao" to "audiotrack,opensles", "profile" to "fast",
                "video-sync" to "audio", "demuxer-max-bytes" to "67108864", "demuxer-max-back-bytes" to "67108864",
                "sub-font-provider" to "auto", "input-default-bindings" to "no", "keep-open" to "yes", "force-window" to "no", "idle" to "yes",
            ),
            sink.set,
        )
    }

    @Test
    fun everyFieldMapsToItsOption() {
        val sink = Recorder()
        MpvOptions(
            configDir = File("/c"), cacheDir = File("/k"), vo = VideoOutput.GpuNext, hwdec = HwdecMode.No, tlsCaFile = File("/ca.pem"),
            audioLanguages = listOf("ja", "en"), subtitleLanguages = listOf("en"), deband = true, interpolation = true, displayFps = 120.0,
            extra = mapOf("vo" to "null"),
        ).applyTo(sink)
        assertEquals("yes", sink.set["config"])
        assertEquals("/c", sink.set["config-dir"])
        assertEquals("/k", sink.set["gpu-shader-cache-dir"])
        assertEquals("/k", sink.set["icc-cache-dir"])
        assertEquals("no", sink.set["hwdec"])
        assertEquals(null, sink.set["tls-verify"], "the core verifies already")
        assertEquals("/ca.pem", sink.set["tls-ca-file"])
        assertEquals("ja,en", sink.set["alang"])
        assertEquals("en", sink.set["slang"])
        assertEquals("yes", sink.set["deband"])
        assertEquals("yes", sink.set["interpolation"])
        assertEquals("120.0", sink.set["display-fps-override"])
        assertEquals("null", sink.set["vo"], "extra wins over the field")
    }

    @Test
    fun turningVerificationOffIsExplicit() {
        val sink = Recorder()
        MpvOptions(tlsVerify = false).applyTo(sink)
        assertEquals("no", sink.set["tls-verify"])
    }

    /** A file started before the surface or the renderer exists must still open its video output. */
    @Test
    fun everyCoreStartsWithTheNullOutput() {
        for (options in listOf(MpvOptions(), MpvOptions(vo = VideoOutput.GpuNext), MpvOptions.forCanvas())) {
            val sink = Recorder()
            options.applyTo(sink)
            assertEquals("null", sink.set["vo"], "for vo=${options.vo.value}")
        }
    }

    @Test
    fun theCanvasNeedsNoWindowContext() {
        val sink = Recorder()
        MpvOptions.forCanvas().applyTo(sink)
        assertEquals(null, sink.set["gpu-context"])
        assertEquals(null, sink.set["opengl-es"])
    }

    /** An option that mpv refuses is reported with its name and value, not dropped (#83). */
    @Test
    fun aRefusedOptionThrowsWithItsName() {
        val e = assertFailsWith<MpvException> { MpvOptions(extra = mapOf("no-such-option" to "1")).applyTo(Recorder(setOf("no-such-option"))) }
        assertEquals(MpvError.OPTION_NOT_FOUND, e.error)
        assertTrue("no-such-option=1" in e.message.orEmpty(), "${e.message}")
    }

    /** Without a config dir, an unknown profile can only be a mistake. */
    @Test
    fun anUnknownProfileWithoutAConfigDirThrows() {
        val e = assertFailsWith<MpvException> { MpvOptions(profile = "mine").applyTo(Recorder(setOf("profile"))) }
        assertTrue("profile=mine" in e.message.orEmpty(), "${e.message}")
    }

    /** mpv.conf is read during mpv_initialize, so a profile it defines is applied after it (#83). */
    @Test
    fun aProfileOfTheConfigDirWaitsForInitialize() {
        val sink = Recorder(setOf("profile"))
        val deferred = MpvOptions(configDir = File("/c"), profile = "mine").applyTo(sink)
        assertEquals("mine", deferred)
        assertEquals("yes", sink.set["keep-open"], "the options after the profile are still sent")
    }

    /** A built-in profile goes with the fields, so mpv.conf can still change what it sets. */
    @Test
    fun aBuiltInProfileIsAppliedBeforeInitialize() {
        val sink = Recorder()
        assertNull(MpvOptions(configDir = File("/c")).applyTo(sink))
        assertEquals("fast", sink.set["profile"])
    }
}
