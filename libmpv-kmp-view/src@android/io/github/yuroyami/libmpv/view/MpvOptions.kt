package io.github.yuroyami.libmpv.view

import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.HwdecMode
import io.github.yuroyami.libmpv.KeepOpenMode
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommand
import io.github.yuroyami.libmpv.MpvError
import io.github.yuroyami.libmpv.MpvException
import io.github.yuroyami.libmpv.MpvResult
import io.github.yuroyami.libmpv.getOrThrow
import io.github.yuroyami.libmpv.SubFontProvider
import io.github.yuroyami.libmpv.VideoOutput
import io.github.yuroyami.libmpv.VideoSyncMode
import java.io.File

/**
 * How a core starts: one field per mpv option, with the value a phone player wants as the default.
 *
 * [start] applies the options, initialises the core, and applies a profile that only `mpv.conf` defines.
 * The order decides which value wins, from weakest to strongest:
 * 1. The fields, then [extra], set before `mpv_initialize`.
 * 2. `mpv.conf` in [configDir], which mpv reads during `mpv_initialize`.
 * 3. A [profile] that `mpv.conf` defines, applied after `mpv_initialize`. A built-in profile, such as the
 *    default `fast`, is applied with the fields, so `mpv.conf` can still change what it sets.
 *
 * An option that mpv refuses throws an [MpvException] that names it, so a typo in [extra] is not lost.
 */
public data class MpvOptions(
    /** `config-dir`. When set, mpv reads `mpv.conf` and `input.conf` there and starts with `config=yes`. */
    val configDir: File? = null,
    /** `gpu-shader-cache-dir` and `icc-cache-dir`. Compiled shaders survive restarts; first play is faster with it. */
    val cacheDir: File? = null,
    /** The kind of Android surface that shows the video. */
    val surfaceType: SurfaceType = SurfaceType.Surface,
    /**
     * The `vo` set when a surface is attached. The core starts with `vo=null`, which always opens, so a file
     * started before the surface keeps its video. `Gpu` is the OpenGL ES renderer, `GpuNext` libplacebo's newer path.
     */
    val vo: VideoOutput = VideoOutput.Gpu,
    /** `hwdec`. `Auto` tries MediaCodec first; `No` is software; `MediacodecCopy` is hardware decode with a copy, for filters that need system memory. */
    val hwdec: HwdecMode = HwdecMode.Auto,
    /** `hwdec-codecs`. The codecs hardware decoding is allowed for. */
    val hwdecCodecs: String = "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1",
    /** `ao`. AudioTrack first, OpenSL ES as the fallback. */
    val ao: String = "audiotrack,opensles",
    /** `profile`. `fast` turns off the expensive scalers; `high-quality` is for a TV box, not a phone. */
    val profile: String? = "fast",
    /** `video-sync`. `Audio` is the phone default; `DisplayResample` needs a stable refresh rate and `displayFps`. */
    val videoSync: VideoSyncMode = VideoSyncMode.Audio,
    /** `display-fps-override`. The panel's refresh rate, for the `display-*` sync modes. `MpvView` fills it from the display when null. */
    val displayFps: Double? = null,
    /** `interpolation`. Motion interpolation; only meaningful with a `display-*` sync mode. */
    val interpolation: Boolean = false,
    /**
     * `tls-verify`. Every core checks https certificates from the start, against the certificate authorities the
     * app trusts (its network security config). False turns the check off, so any https server is accepted.
     */
    val tlsVerify: Boolean = true,
    /** `tls-ca-file`. A PEM file of certificate authorities to trust instead of the app's. Null keeps the app's. */
    val tlsCaFile: File? = null,
    /** `alang`. Preferred audio languages, first match wins. */
    val audioLanguages: List<String> = emptyList(),
    /** `slang`. Preferred subtitle languages. */
    val subtitleLanguages: List<String> = emptyList(),
    /** `demuxer-max-bytes` and `demuxer-max-back-bytes`. mpv's defaults are sized for a desktop. */
    val demuxerMaxBytes: Long = 64L * 1024 * 1024,
    /** `deband`. Cheap on the GPU and hides banding in dark gradients. */
    val deband: Boolean = false,
    /** `sub-font-provider`. `Auto` reads the system fonts through fontconfig. `None` uses only the fonts a file brings. */
    val subFontProvider: SubFontProvider = SubFontProvider.Auto,
    /** `input-default-bindings`. Off: an app draws its own controls. */
    val inputDefaultBindings: Boolean = false,
    /** `keep-open`. `Yes` holds the last frame at the end instead of going idle, which is what a player screen wants. */
    val keepOpen: KeepOpenMode = KeepOpenMode.Yes,
    /** Any other option, applied last, so an entry here wins over the fields above. */
    val extra: Map<String, String> = emptyMap(),
) {

    /** Where options go. [Mpv] is one; the host test records through another. Answers the failure, or null. */
    internal fun interface OptionSink {
        fun option(name: String, value: String): MpvResult.Fail?
    }

    /**
     * Applies the options to [mpv] before `mpv_initialize`. Throws an [MpvException] that names the first option
     * that mpv refuses. A [profile] that only `mpv.conf` defines is unknown before `mpv_initialize`, so this
     * call throws for it too: use [start] when [configDir] holds the profile.
     */
    public fun applyTo(mpv: Mpv) {
        applyTo(sinkOf(mpv))?.let { profile ->
            throw MpvException(MpvError.OPTION_NOT_FOUND, "profile=$profile is unknown before mpv_initialize; start() applies a profile of mpv.conf")
        }
    }

    /**
     * Applies the options to [mpv], initialises it, then applies a [profile] that `mpv.conf` in [configDir]
     * defines. Throws an [MpvException] that names the option, or the profile, that mpv refuses, and when
     * `mpv_initialize` fails. The caller still owns [mpv] after a failure and closes it.
     */
    @OptIn(InternalLibmpvKmpApi::class)
    public fun start(mpv: Mpv): Unit = start(mpv) {}

    /** [start] that runs [configure] after these options and before the core initialises, so [configure] wins. */
    @InternalLibmpvKmpApi
    public fun start(mpv: Mpv, configure: (Mpv) -> Unit) {
        val profileFromConfig = applyTo(sinkOf(mpv))
        configure(mpv)
        mpv.initialize().getOrThrow()
        if (profileFromConfig != null) {
            val applied = mpv.command(MpvCommand.of("apply-profile", profileFromConfig))
            if (applied is MpvResult.Fail) throw unknownProfile(profileFromConfig, applied)
        }
    }

    private fun sinkOf(mpv: Mpv) = OptionSink { name, value -> mpv.setOption(name, value) as? MpvResult.Fail }

    private fun unknownProfile(profile: String, fail: MpvResult.Fail) =
        MpvException(fail.error, "profile=$profile: neither mpv nor mpv.conf in $configDir defines it")

    /**
     * Sends the options to [sink] and throws for the first one it refuses. Answers the profile to apply after
     * `mpv_initialize`: one that mpv refused before it, while [configDir] can still define it.
     */
    internal fun applyTo(sink: OptionSink): String? {
        val strict = OptionSink { name, value ->
            sink.option(name, value)?.let { throw MpvException(it.error, "option $name=$value") }
        }
        return applyAll(strict) { profile ->
            val refused = sink.option("profile", profile) ?: return@applyAll null
            if (configDir == null) throw MpvException(refused.error, "option profile=$profile")
            profile
        }
    }

    private fun applyAll(sink: OptionSink, applyProfile: (String) -> String?): String? {
        val dir = configDir
        if (dir != null) { sink.option("config", "yes"); sink.option("config-dir", dir.absolutePath) } else sink.option("config", "no")
        cacheDir?.let { sink.option("gpu-shader-cache-dir", it.absolutePath); sink.option("icc-cache-dir", it.absolutePath) }
        // A window-less vo would fail and drop the video track; null always opens, and the surface brings vo.
        sink.option("vo", VideoOutput.Null.value)
        // The canvas renderer has no window, so the window context options do not apply to it.
        if (vo != VideoOutput.Libmpv) {
            sink.option("gpu-context", "android")
            sink.option("opengl-es", "yes")
        }
        sink.option("hwdec", hwdec.value)
        sink.option("hwdec-codecs", hwdecCodecs)
        sink.option("ao", ao)
        val deferredProfile = profile?.let(applyProfile)
        sink.option("video-sync", videoSync.mpvName)
        displayFps?.let { sink.option("display-fps-override", it.toString()) }
        if (interpolation) sink.option("interpolation", "yes")
        if (!tlsVerify) sink.option("tls-verify", "no")
        tlsCaFile?.let { sink.option("tls-ca-file", it.absolutePath) }
        if (audioLanguages.isNotEmpty()) sink.option("alang", audioLanguages.joinToString(","))
        if (subtitleLanguages.isNotEmpty()) sink.option("slang", subtitleLanguages.joinToString(","))
        sink.option("demuxer-max-bytes", demuxerMaxBytes.toString())
        sink.option("demuxer-max-back-bytes", demuxerMaxBytes.toString())
        if (deband) sink.option("deband", "yes")
        sink.option("sub-font-provider", subFontProvider.mpvName)
        sink.option("input-default-bindings", if (inputDefaultBindings) "yes" else "no")
        sink.option("keep-open", keepOpen.mpvName)
        // No window until a surface exists, or mpv aborts; and stay alive between files.
        sink.option("force-window", "no")
        sink.option("idle", "yes")
        for ((name, value) in extra) sink.option(name, value)
        return deferredProfile
    }

    /** Options for other ways to show the video. */
    public companion object {
        /** Options for the Compose canvas renderer: `vo=libmpv`, and no window context. */
        public fun forCanvas(): MpvOptions = MpvOptions(vo = VideoOutput.Libmpv)
    }
}
