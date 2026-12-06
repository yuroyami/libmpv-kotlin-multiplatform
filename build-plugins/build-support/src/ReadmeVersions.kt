package io.github.yuroyami.libmpv.buildtools

/** Compares the versions that README.md names with the pins of depinfo.sh, so the README cannot fall behind a bump. */
object ReadmeVersions {
    /** Each row of the README's component table, by its first cell, and the pin it names. */
    val rows: Map<String, String> = linkedMapOf(
        "mpv" to "v_mpv", "FFmpeg" to "v_ffmpeg", "libass" to "v_libass", "libplacebo" to "v_libplacebo",
        "dav1d" to "v_dav1d", "Mbed TLS" to "v_mbedtls", "HarfBuzz" to "v_harfbuzz", "FreeType" to "v_freetype",
        "FriBidi" to "v_fribidi", "libunibreak" to "v_unibreak", "Lua" to "v_lua", "libxml2" to "v_libxml2",
        "fontconfig" to "v_fontconfig", "alsa-lib" to "v_alsa", "zlib" to "v_zlib", "Android NDK" to "v_ndk",
        "llvm-mingw" to "tool_llvm_mingw",
    )

    private val assignment = Regex("""^((?:v|tool)_[a-z0-9_]+)=(\S+)$""", RegexOption.MULTILINE)
    private val row = Regex("""^\|\s*([^|]+?)\s*\|\s*([^|,\s]+)""", RegexOption.MULTILINE)
    private val feature = Regex("""mpv (\S+) and FFmpeg (\S+?),""")

    /** One line per README version that differs from its pin, or that the README lacks. Empty when they agree. */
    fun differences(readme: String, depinfo: String): List<String> {
        val pins = assignment.findAll(depinfo).associate { it.groupValues[1] to it.groupValues[2] }
        val table = row.findAll(readme).associate { it.groupValues[1] to it.groupValues[2] }
        val found = mutableListOf<String>()
        fun compare(where: String, named: String?, pin: String) {
            val pinned = pins[pin] ?: return found.plusAssign("depinfo.sh has no $pin")
            if (named != pinned) found += "$where: the README names ${named ?: "nothing"}, $pin is $pinned"
        }
        rows.forEach { (name, pin) -> compare("the $name row", table[name], pin) }
        val line = feature.find(readme)
        compare("the feature list's mpv", line?.groupValues?.get(1), "v_mpv")
        compare("the feature list's FFmpeg", line?.groupValues?.get(2), "v_ffmpeg")
        return found
    }
}
