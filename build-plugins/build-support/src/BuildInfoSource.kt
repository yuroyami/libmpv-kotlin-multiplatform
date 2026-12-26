package io.github.yuroyami.libmpv.buildtools

/** The Kotlin source of `BuildInfo`, from the text of depinfo.sh. Throws [IllegalStateException] naming any absent pin. */
fun renderBuildInfo(depinfo: String, version: String, minSdk: Int): String =
    BuildInfoSource.render(BuildInfoSource.parsePins(depinfo), version, minSdk)

/** Writes BuildInfo.kt from the pins in buildscripts/include/depinfo.sh, so code and docs cannot disagree about what is inside. */
object BuildInfoSource {
    private val pinLine = Regex("""^v_([a-z0-9_]+)=(\S+)$""", RegexOption.MULTILINE)

    /** Every `v_<name>=<value>` line of depinfo.sh, keyed by name. */
    fun parsePins(text: String): Map<String, String> =
        pinLine.findAll(text).associate { it.groupValues[1] to it.groupValues[2] }

    /** The Kotlin source of BuildInfo. Throws [IllegalStateException] naming any pin that is absent. */
    fun render(pins: Map<String, String>, version: String, minSdk: Int): String {
        fun pin(key: String): String = pins[key] ?: error("depinfo.sh has no v_$key")
        return """
            |// Written by `./kotlin do updateBuildInfo` from buildscripts/include/depinfo.sh. Do not edit.
            |package io.github.yuroyami.libmpv
            |
            |/**
            | * What this build of libmpv-kotlin-multiplatform contains. Readable before any core exists. Once a core is
            | * initialised, mpv reports the same through its `mpv-version` and `ffmpeg-version` properties.
            | */
            |public object BuildInfo {
            |    /** The libmpv-kotlin-multiplatform artifact version. */
            |    public const val LIBMPV_KMP: String = "$version"
            |    /** The mpv release, without the leading v. */
            |    public const val MPV: String = "${pin("mpv")}"
            |    /** The FFmpeg release, without the leading n. */
            |    public const val FFMPEG: String = "${pin("ffmpeg")}"
            |    /** libass, which draws the subtitles. */
            |    public const val LIBASS: String = "${pin("libass")}"
            |    /** libplacebo, the GPU renderer behind `vo=gpu-next`. */
            |    public const val LIBPLACEBO: String = "${pin("libplacebo")}"
            |    /** dav1d, the AV1 decoder. */
            |    public const val DAV1D: String = "${pin("dav1d")}"
            |    /** Mbed TLS, for https and other TLS connections. */
            |    public const val MBEDTLS: String = "${pin("mbedtls")}"
            |    /** HarfBuzz, which shapes the subtitle text. */
            |    public const val HARFBUZZ: String = "${pin("harfbuzz")}"
            |    /** FreeType, which reads the fonts. */
            |    public const val FREETYPE: String = "${pin("freetype")}"
            |    /** FriBidi, for text that runs from right to left. */
            |    public const val FRIBIDI: String = "${pin("fribidi")}"
            |    /** libunibreak, which finds the line breaks. */
            |    public const val LIBUNIBREAK: String = "${pin("unibreak")}"
            |    /** Lua, for scripts. The iOS builds have none. */
            |    public const val LUA: String = "${pin("lua")}"
            |    /** libxml2: FFmpeg's DASH demuxer, and fontconfig's configuration parser. */
            |    public const val LIBXML2: String = "${pin("libxml2")}"
            |    /** fontconfig, libass's font provider on Android and Linux. macOS and iOS use CoreText, Windows DirectWrite. */
            |    public const val FONTCONFIG: String = "${pin("fontconfig")}"
            |    /** alsa-lib, linked into the Linux libraries only. */
            |    public const val ALSA_LIB: String = "${pin("alsa")}"
            |    /** zlib, built into the Windows library only. The other platforms link the system's. */
            |    public const val ZLIB: String = "${pin("zlib")}"
            |    /** The Android NDK the libraries were compiled with. */
            |    public const val NDK: String = "${pin("ndk")}"
            |    /** The lowest Android API level the libraries were compiled for. */
            |    public const val MIN_SDK: Int = $minSdk
            |    /** The ABIs the AAR carries. */
            |    public val ABIS: List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            |}
            |""".trimMargin()
    }
}
