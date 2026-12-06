package io.github.yuroyami.libmpv.buildtools

import kotlin.test.Test
import kotlin.test.assertEquals

class ReadmeVersionsTest {
    private val depinfo = ReadmeVersions.rows.values.joinToString("\n") { "$it=1.${it.length}" } + "\nv_mpv=0.42.0\nv_ffmpeg=9.1\n"

    private fun readme(mpv: String, ffmpeg: String, featureMpv: String = mpv): String =
        "- mpv $featureMpv and FFmpeg $ffmpeg, built for arm64.\n\n| Library | Version | License |\n|---|---|---|\n" +
            ReadmeVersions.rows.entries.joinToString("\n") { (name, pin) ->
                val version = when (pin) { "v_mpv" -> mpv; "v_ffmpeg" -> "$ffmpeg, with flags"; else -> "1.${pin.length}" }
                "| $name | $version | MIT |"
            }

    @Test
    fun aReadmeThatNamesEveryPinPasses() {
        assertEquals(emptyList(), ReadmeVersions.differences(readme("0.42.0", "9.1"), depinfo))
    }

    @Test
    fun anOldVersionInTheTableOrTheFeatureListFails() {
        assertEquals(
            listOf("the mpv row: the README names 0.41.0, v_mpv is 0.42.0", "the feature list's mpv: the README names 0.41.0, v_mpv is 0.42.0"),
            ReadmeVersions.differences(readme("0.41.0", "9.1"), depinfo),
        )
        assertEquals(
            listOf("the feature list's mpv: the README names 0.40.0, v_mpv is 0.42.0"),
            ReadmeVersions.differences(readme("0.42.0", "9.1", featureMpv = "0.40.0"), depinfo),
        )
    }

    @Test
    fun theRealReadmeNamesThePins() {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { it.resolve("buildscripts/include/depinfo.sh").exists() }
        assertEquals(emptyList(), ReadmeVersions.differences(root.resolve("README.md").readText(), root.resolve("buildscripts/include/depinfo.sh").readText()))
    }
}
