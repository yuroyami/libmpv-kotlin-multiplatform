package io.github.yuroyami.libmpv.buildtools

import java.io.File

/**
 * Refuses Android native libraries that are incomplete, built for another architecture, misaligned,
 * linked for a newer API than the AAR's minSdk, missing a JNI function, or carrying an old libc++. Each rule is a
 * failure that reached a device once, or would have.
 */
object AndroidNativeChecks {
    /** Every Android ABI the release carries, in the order the builds run. */
    val ABIS: List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    /** Google Play requires 16 KB page alignment on 64-bit devices; the 32-bit ABIs are reported only. */
    val ABIS_REQUIRING_16K: Set<String> = setOf("arm64-v8a", "x86_64")

    const val MIN_ALIGN: Long = 16384

    /** The library the JNI sources of libmpv-kmp-native compile to. */
    const val JNI_LIB: String = "libmpv_kmp_jni.so"

    /** The C++ library. The libc++ marker must be in it. */
    const val LIBCXX: String = "libc++_shared.so"

    /**
     * What each library of a licence must contain. FFmpeg writes its licence into each of its libraries, and mpv its build
     * options. LGPL and GPL are the two values of a natives module's `licence` setting.
     */
    private val LICENCE_MARKERS: Map<String, Pair<String, String>> = mapOf(
        "LGPL" to ("license: LGPL version 3 or later" to "-Dgpl=false"),
        "GPL" to ("license: GPL version 3 or later" to "-Dgpl=true"),
    )

    private val FFMPEG_LIBS: Set<String> =
        setOf("libavcodec.so", "libavfilter.so", "libavformat.so", "libavutil.so", "libswresample.so", "libswscale.so")

    /** The ELF machine and class of each ABI: `e_machine`, then true for 64-bit. */
    private val MACHINES: Map<String, Pair<Int, Boolean>> = mapOf(
        "arm64-v8a" to (183 to true),
        "armeabi-v7a" to (40 to false),
        "x86_64" to (62 to true),
        "x86" to (3 to false),
    )

    /** The ABIs in [env], a comma-separated list such as `LIBMPV_KMP_ABIS`. All of [ABIS] when it is unset or blank. */
    fun requiredAbis(env: String?): List<String> =
        env?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)?.takeIf { it.isNotEmpty() } ?: ABIS

    /**
     * Every problem in [root] for [abis], as one sentence each. Empty means ready. [jniLib] must export
     * every name in [jniSymbols] (see [JniNames]), and [libcxxMarker] is searched in [LIBCXX]; null skips
     * the check. With a [licence], `LGPL` or `GPL`, FFmpeg and mpv must say that they were built under it.
     */
    fun findProblems(
        root: File,
        abis: List<String>,
        files: List<String>,
        minApi: Int,
        jniLib: String?,
        jniSymbols: Collection<String>,
        libcxxMarker: String?,
        licence: String? = null,
    ): List<String> {
        val markers = licence?.let { checkNotNull(LICENCE_MARKERS[it]) { "licence is $it, not one of ${LICENCE_MARKERS.keys}" } }
        val problems = mutableListOf<String>()
        for (abi in abis) {
            val dir = File(root, abi)
            for (lib in files) {
                val file = File(dir, lib)
                if (!file.isFile) {
                    problems += "$abi/$lib is missing"
                    continue
                }
                // Only the headers, a few hundred bytes: the libraries are 142 MB together.
                val header = runCatching { Elf.headerBytes(file) }.getOrNull()
                val aligns = header?.let { runCatching { Elf.loadAlignments(it) }.getOrNull() }
                if (header == null || aligns == null) {
                    problems += "$abi/$lib is not an ELF file"
                    continue
                }
                val expected = MACHINES[abi]
                if (expected != null && (Elf.machine(header) != expected.first || Elf.is64(header) != expected.second)) {
                    val bits = if (Elf.is64(header)) 64 else 32
                    problems += "$abi/$lib is a $bits-bit ELF for machine ${Elf.machine(header)}, not for $abi"
                    continue
                }
                val smallest = aligns.minOrNull() ?: 0L
                if (smallest < MIN_ALIGN && abi in ABIS_REQUIRING_16K) {
                    problems += "$abi/$lib has a LOAD segment aligned to $smallest bytes; 16384 is required"
                }
                val api = Elf.androidApiLevel(header)
                if (api != null && api > minApi) {
                    problems += "$abi/$lib is linked for API $api, above the AAR's minSdk $minApi"
                }
                // Both reads take the whole file; both libraries are small once stripped.
                if (lib == jniLib && jniSymbols.isNotEmpty()) {
                    val exported = runCatching { Elf.exportedSymbols(file.readBytes()) }.getOrDefault(emptySet())
                    val missing = jniSymbols.filterNot { it in exported }
                    if (missing.isNotEmpty()) {
                        problems += "$abi/$lib does not export ${missing.size} of the ${jniSymbols.size} JNI functions " +
                            "the Kotlin code declares, such as ${missing.first()}"
                    }
                }
                if (lib == LIBCXX && libcxxMarker != null && !file.readBytes().containsAscii(libcxxMarker)) {
                    problems += "$abi/$lib is an older libc++ than the NDK r29 one mpv needs"
                }
                val marker = when (lib) {
                    in FFMPEG_LIBS -> markers?.first
                    "libmpv.so" -> markers?.second
                    else -> null
                }
                if (marker != null && !file.readBytes().containsAscii(marker)) {
                    problems += "$abi/$lib is no $licence build: it does not contain \"$marker\""
                }
            }
        }
        return problems
    }

    /** The failure text for [problems]. */
    fun failureMessage(problems: List<String>): String =
        "Native libraries are not ready to ship:\n" + problems.joinToString("\n") { "  - $it" } +
            "\nBuild them with buildscripts/buildall.sh --arch <arch>, or fetch a release's with " +
            ".github/scripts/fetch-natives.sh <tag>. A laptop with one architecture sets LIBMPV_KMP_ABIS=<abi>."

    /**
     * Copies `<abi>/<file>` from [root] to `lib/<abi>/<file>` in [out] for every ABI that has all [files].
     * [out] is cleared first. Returns one warning per ABI that is left out.
     */
    fun packageNatives(root: File, files: List<String>, out: File): List<String> {
        out.deleteRecursively()
        out.mkdirs()
        val warnings = mutableListOf<String>()
        for (abi in ABIS) {
            val missing = files.filterNot { File(root, "$abi/$it").isFile }
            if (missing.isNotEmpty()) {
                val what = if (missing.size == files.size) "has none of the libraries" else "lacks ${missing.joinToString()}"
                warnings += "$abi $what, so the jar carries no $abi libraries"
                continue
            }
            val target = File(out, "lib/$abi").apply { mkdirs() }
            files.forEach { File(root, "$abi/$it").copyTo(File(target, it), overwrite = true) }
        }
        return warnings
    }

    private fun ByteArray.containsAscii(text: String): Boolean =
        String(this, Charsets.ISO_8859_1).contains(text)
}
