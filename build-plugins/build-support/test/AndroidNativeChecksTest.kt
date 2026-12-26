package io.github.yuroyami.libmpv.buildtools

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AndroidNativeChecksTest {

    /** The settings of libmpv-kmp-android-natives. */
    private object Core {
        val files: List<String> = listOf(
            "libavcodec.so", "libavfilter.so", "libavformat.so", "libavutil.so",
            "libswresample.so", "libswscale.so", "libmpv.so", AndroidNativeChecks.JNI_LIB, AndroidNativeChecks.LIBCXX,
        )
        const val MIN_API: Int = 21
        const val PROBE: String = "Java_io_github_yuroyami_libmpv_jni_MpvNative_create"
        const val MARKER: String = "from_chars_floating"
    }


    /** The JNI functions the checks want from [AndroidNativeChecks.JNI_LIB] in these tests. */
    private val jniSymbols = listOf(Core.PROBE, "Java_io_github_yuroyami_libmpv_jni_MpvNative_destroy")

    private fun findProblems(root: File, abis: List<String>): List<String> =
        AndroidNativeChecks.findProblems(root, abis, Core.files, Core.MIN_API, AndroidNativeChecks.JNI_LIB, jniSymbols, Core.MARKER)

    private fun machineOf(is64: Boolean): Int = if (is64) 183 else 40

    /**
     * A minimal little-endian ELF: one PT_LOAD per alignment given, a PT_NOTE holding the NDK's
     * Android note when [apiLevel] is set, then [payload], then a `.dynsym` that defines [exports]
     * and the section headers that point at it.
     */
    private fun fakeElf(
        is64: Boolean,
        aligns: List<Long>,
        payload: String = "",
        apiLevel: Int? = null,
        machine: Int = machineOf(is64),
        exports: List<String> = emptyList(),
        undefined: List<String> = emptyList(),
    ): ByteArray {
        val headerSize = if (is64) 0x40 else 0x34
        val phentsize = if (is64) 0x38 else 0x20
        val shentsize = if (is64) 0x40 else 0x28
        val symSize = if (is64) 24 else 16
        val phnum = aligns.size + if (apiLevel != null) 1 else 0
        val note = apiLevel?.let(::androidNote) ?: ByteArray(0)
        val noteOffset = headerSize + phentsize * phnum
        val payloadOffset = noteOffset + note.size

        // .dynstr: a leading empty name, then each symbol name.
        val symbols = listOf("" to false) + exports.map { it to true } + undefined.map { it to false }
        val strtab = java.io.ByteArrayOutputStream().apply { write(0) }
        val nameOffsets = symbols.map { (name, _) ->
            if (name.isEmpty()) 0 else strtab.size().also { strtab.write((name + "\u0000").toByteArray(Charsets.ISO_8859_1)) }
        }
        val strOffset = payloadOffset + payload.length
        val symOffset = strOffset + strtab.size()
        val shOffset = symOffset + symSize * symbols.size
        val buf = ByteBuffer.allocate(shOffset + shentsize * 3).order(ByteOrder.LITTLE_ENDIAN)

        buf.put(0, 0x7f.toByte()).put(1, 'E'.code.toByte()).put(2, 'L'.code.toByte()).put(3, 'F'.code.toByte())
        buf.put(4, (if (is64) 2 else 1).toByte()) // EI_CLASS
        buf.put(5, 1.toByte()) // little endian
        buf.putShort(0x12, machine.toShort())
        if (is64) {
            buf.putLong(0x20, headerSize.toLong()).putLong(0x28, shOffset.toLong())
            buf.putShort(0x36, phentsize.toShort()).putShort(0x38, phnum.toShort())
            buf.putShort(0x3a, shentsize.toShort()).putShort(0x3c, 3)
        } else {
            buf.putInt(0x1c, headerSize).putInt(0x20, shOffset)
            buf.putShort(0x2a, phentsize.toShort()).putShort(0x2c, phnum.toShort())
            buf.putShort(0x2e, shentsize.toShort()).putShort(0x30, 3)
        }
        aligns.forEachIndexed { i, align ->
            val base = headerSize + i * phentsize
            buf.putInt(base, 1) // PT_LOAD
            if (is64) buf.putLong(base + 0x30, align) else buf.putInt(base + 0x1c, align.toInt())
        }
        if (apiLevel != null) {
            val base = headerSize + aligns.size * phentsize
            buf.putInt(base, 4) // PT_NOTE
            if (is64) {
                buf.putLong(base + 0x08, noteOffset.toLong()).putLong(base + 0x20, note.size.toLong())
            } else {
                buf.putInt(base + 0x04, noteOffset).putInt(base + 0x10, note.size)
            }
        }
        buf.position(noteOffset)
        buf.put(note)
        buf.put(payload.toByteArray(Charsets.ISO_8859_1))
        buf.put(strtab.toByteArray())
        symbols.forEachIndexed { i, (_, defined) ->
            val base = symOffset + i * symSize
            val info = if (i == 0) 0 else (1 shl 4) or 2 // STB_GLOBAL, STT_FUNC
            val shndx = if (defined) 7 else 0
            buf.putInt(base, nameOffsets[i])
            if (is64) {
                buf.put(base + 4, info.toByte()).putShort(base + 6, shndx.toShort())
            } else {
                buf.put(base + 12, info.toByte()).putShort(base + 14, shndx.toShort())
            }
        }
        // Section 0 is the null section, 1 is .dynsym, 2 is .dynstr.
        fun section(index: Int, type: Int, offset: Int, size: Int, link: Int, entrySize: Int) {
            val base = shOffset + index * shentsize
            buf.putInt(base + 4, type)
            if (is64) {
                buf.putLong(base + 0x18, offset.toLong()).putLong(base + 0x20, size.toLong())
                buf.putInt(base + 0x28, link).putLong(base + 0x38, entrySize.toLong())
            } else {
                buf.putInt(base + 0x10, offset).putInt(base + 0x14, size)
                buf.putInt(base + 0x18, link).putInt(base + 0x24, entrySize)
            }
        }
        section(1, 11, symOffset, symSize * symbols.size, link = 2, entrySize = symSize)
        section(2, 3, strOffset, strtab.size(), link = 0, entrySize = 0)
        return buf.array()
    }

    /** NT_ANDROID_TYPE_IDENT: name "Android", then the API level as the first word of the description. */
    private fun androidNote(apiLevel: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(8).putInt(4).putInt(1).put("Android\u0000".toByteArray(Charsets.ISO_8859_1)).putInt(apiLevel)
            .array()

    private fun completeAbi(root: File, abi: String, is64: Boolean, align: Long) {
        val dir = File(root, abi).apply { mkdirs() }
        val machine = mapOf("arm64-v8a" to 183, "armeabi-v7a" to 40, "x86_64" to 62, "x86" to 3).getValue(abi)
        for (lib in Core.files) {
            val payload = if (lib == AndroidNativeChecks.LIBCXX) Core.MARKER else ""
            val exports = if (lib == AndroidNativeChecks.JNI_LIB) jniSymbols else emptyList()
            File(dir, lib).writeBytes(
                fakeElf(is64, listOf(align, align), payload, apiLevel = Core.MIN_API, machine = machine, exports = exports),
            )
        }
    }

    private fun root(): File = createTempDirectory("libmpv-kmp-check").toFile()

    /** The check reads a library's header, program headers and notes, not the megabytes behind them. */
    @Test
    fun theHeaderReadSkipsTheBodyOfALibrary() {
        val bytes = fakeElf(is64 = true, aligns = listOf(16384L, 16384L), payload = "x".repeat(1 shl 20), apiLevel = 21)
        val file = File(root(), "libbig.so").apply { writeBytes(bytes) }
        val header = Elf.headerBytes(file)
        assertTrue(header.size < 4096, "read ${header.size} bytes of ${bytes.size}")
        assertEquals(Elf.loadAlignments(bytes), Elf.loadAlignments(header))
        assertEquals(21, Elf.androidApiLevel(header))
    }

    /** An LGPL jar must never carry a GPL build. "LGPL version 3" holds the text "GPL version 3", so both ways are tested. */
    @Test
    fun eachLibraryMustSayTheLicenceOfItsModule() {
        fun tree(ffmpeg: String, mpv: String): File = root().also { root ->
            completeAbi(root, "arm64-v8a", is64 = true, align = 16384)
            for (lib in Core.files) {
                val payload = when {
                    lib == "libmpv.so" -> mpv
                    lib.startsWith("libav") || lib.startsWith("libsw") -> ffmpeg
                    else -> continue
                }
                File(root, "arm64-v8a/$lib").writeBytes(
                    fakeElf(true, listOf(16384L, 16384L), payload, apiLevel = Core.MIN_API, machine = 183),
                )
            }
        }
        fun problems(root: File, licence: String) = AndroidNativeChecks.findProblems(
            root, listOf("arm64-v8a"), Core.files, Core.MIN_API, AndroidNativeChecks.JNI_LIB, jniSymbols, Core.MARKER, licence,
        )
        val lgpl = tree("libavutil license: LGPL version 3 or later", "-Dlua=enabled -Dgpl=false")
        val gpl = tree("libavutil license: GPL version 3 or later", "-Dlua=enabled -Dgpl=true")
        assertEquals(emptyList(), problems(lgpl, "LGPL"))
        assertEquals(emptyList(), problems(gpl, "GPL"))
        assertEquals(7, problems(gpl, "LGPL").size)
        assertEquals(7, problems(lgpl, "GPL").size)
    }

    @Test
    fun aCompleteAlignedTreePasses() {
        val root = root()
        completeAbi(root, "arm64-v8a", is64 = true, align = 16384)
        completeAbi(root, "armeabi-v7a", is64 = false, align = 4096)
        assertEquals(emptyList(), findProblems(root, listOf("arm64-v8a", "armeabi-v7a")))
    }

    @Test
    fun aMissingLibraryIsNamed() {
        val root = root()
        completeAbi(root, "arm64-v8a", is64 = true, align = 16384)
        File(root, "arm64-v8a/libmpv.so").delete()
        assertEquals(listOf("arm64-v8a/libmpv.so is missing"), findProblems(root, listOf("arm64-v8a")))
    }

    @Test
    fun aFourKilobyteLoadSegmentFailsOnlyOnThe64BitAbis() {
        val root = root()
        completeAbi(root, "arm64-v8a", is64 = true, align = 4096)
        completeAbi(root, "x86", is64 = false, align = 4096)
        val problems = findProblems(root, listOf("arm64-v8a", "x86"))
        assertEquals(Core.files.size, problems.size)
        assertTrue(problems.all { it.startsWith("arm64-v8a/") && "aligned to 4096" in it }, problems.toString())
    }

    @Test
    fun aJniLibraryBuiltForAnotherPackageIsRefused() {
        val root = root()
        completeAbi(root, "x86_64", is64 = true, align = 16384)
        File(root, "x86_64/${AndroidNativeChecks.JNI_LIB}")
            .writeBytes(fakeElf(true, listOf(16384), machine = 62, exports = listOf("Java_is_xyz_mpv_MPVLib_create")))
        val problems = findProblems(root, listOf("x86_64"))
        assertEquals(1, problems.size)
        assertTrue("2 of the 2 JNI functions" in problems.single() && Core.PROBE in problems.single(), problems.single())
    }

    /** A name in the string table proves nothing: the function has to be defined, as an older build left some out. */
    @Test
    fun aJniFunctionThatIsOnlyNamedIsRefused() {
        val root = root()
        completeAbi(root, "x86_64", is64 = true, align = 16384)
        File(root, "x86_64/${AndroidNativeChecks.JNI_LIB}").writeBytes(
            fakeElf(true, listOf(16384), payload = jniSymbols.joinToString(), machine = 62,
                exports = jniSymbols.take(1), undefined = jniSymbols.drop(1)),
        )
        val problems = findProblems(root, listOf("x86_64"))
        assertEquals(1, problems.size)
        assertTrue("1 of the 2 JNI functions" in problems.single() && jniSymbols[1] in problems.single(), problems.single())
    }

    @Test
    fun aLibraryForAnotherArchitectureIsRefused() {
        val root = root()
        completeAbi(root, "arm64-v8a", is64 = true, align = 16384)
        completeAbi(root, "armeabi-v7a", is64 = false, align = 4096)
        File(root, "arm64-v8a/libmpv.so").writeBytes(fakeElf(true, listOf(16384), machine = 62))
        File(root, "armeabi-v7a/libmpv.so").writeBytes(fakeElf(true, listOf(16384), machine = 40))
        assertEquals(
            listOf(
                "arm64-v8a/libmpv.so is a 64-bit ELF for machine 62, not for arm64-v8a",
                "armeabi-v7a/libmpv.so is a 64-bit ELF for machine 40, not for armeabi-v7a",
            ),
            findProblems(root, listOf("arm64-v8a", "armeabi-v7a")),
        )
    }

    @Test
    fun anArm64LibraryInTheX8664FolderIsRefused() {
        val root = root()
        completeAbi(root, "x86_64", is64 = true, align = 16384)
        File(root, "x86_64/libavutil.so").writeBytes(fakeElf(true, listOf(16384), machine = 183))
        assertEquals(listOf("x86_64/libavutil.so is a 64-bit ELF for machine 183, not for x86_64"), findProblems(root, listOf("x86_64")))
    }

    @Test
    fun aRenderLibraryWithFourKilobyteSegmentsIsRefused() {
        val root = root()
        val dir = File(root, "arm64-v8a").apply { mkdirs() }
        File(dir, "libmpv_kmp_render.so").writeBytes(fakeElf(true, listOf(4096), apiLevel = 26))
        assertEquals(
            listOf("arm64-v8a/libmpv_kmp_render.so has a LOAD segment aligned to 4096 bytes; 16384 is required"),
            AndroidNativeChecks.findProblems(root, listOf("arm64-v8a"), listOf("libmpv_kmp_render.so"), 26, null, emptyList(), null),
        )
    }

    @Test
    fun exportedSymbolsSkipUndefinedNames() {
        val bytes = fakeElf(false, listOf(4096), exports = listOf("a", "b"), undefined = listOf("malloc"))
        assertEquals(setOf("a", "b"), Elf.exportedSymbols(bytes))
        assertEquals(setOf("c"), Elf.exportedSymbols(fakeElf(true, listOf(16384), exports = listOf("c"))))
    }

    @Test
    fun anOldLibcxxIsRefused() {
        val root = root()
        completeAbi(root, "x86_64", is64 = true, align = 16384)
        File(root, "x86_64/libc++_shared.so").writeBytes(fakeElf(true, listOf(16384), "nothing useful", machine = 62))
        val problems = findProblems(root, listOf("x86_64"))
        assertEquals(listOf("x86_64/libc++_shared.so is an older libc++ than the NDK r29 one mpv needs"), problems)
    }

    @Test
    fun aCoreLibraryLinkedAboveTheMinSdkIsRefused() {
        val root = root()
        completeAbi(root, "arm64-v8a", is64 = true, align = 16384)
        File(root, "arm64-v8a/${AndroidNativeChecks.JNI_LIB}")
            .writeBytes(fakeElf(true, listOf(16384), apiLevel = 26, exports = jniSymbols))
        assertEquals(
            listOf("arm64-v8a/${AndroidNativeChecks.JNI_LIB} is linked for API 26, above the AAR's minSdk 21"),
            findProblems(root, listOf("arm64-v8a")),
        )
    }

    @Test
    fun theApiLevelComesFromTheAndroidNote() {
        assertEquals(21, Elf.androidApiLevel(fakeElf(is64 = false, aligns = listOf(4096), apiLevel = 21)))
        assertEquals(26, Elf.androidApiLevel(fakeElf(is64 = true, aligns = listOf(16384), apiLevel = 26)))
        assertEquals(null, Elf.androidApiLevel(fakeElf(is64 = true, aligns = listOf(16384))))
    }

    @Test
    fun aFileThatIsNotElfIsRefused() {
        val root = root()
        completeAbi(root, "x86_64", is64 = true, align = 16384)
        File(root, "x86_64/libavutil.so").writeText("not an object file")
        assertEquals(listOf("x86_64/libavutil.so is not an ELF file"), findProblems(root, listOf("x86_64")))
    }

    /** libmpv-kmp-canvas-android-natives: one library at API 26, with its own JNI functions and no libc++ marker. */
    @Test
    fun theRenderLibraryIsCheckedAgainstItsOwnMinSdk() {
        val root = root()
        val dir = File(root, "x86_64").apply { mkdirs() }
        val symbols = listOf("Java_io_github_yuroyami_libmpv_canvas_MpvRenderNative_create")
        File(dir, "libmpv_kmp_render.so").writeBytes(fakeElf(true, listOf(16384), apiLevel = 26, machine = 62, exports = symbols))
        val render = listOf("libmpv_kmp_render.so")
        fun check(minApi: Int) =
            AndroidNativeChecks.findProblems(root, listOf("x86_64"), render, minApi, render.single(), symbols, null)
        assertEquals(emptyList(), check(26))
        assertEquals(listOf("x86_64/libmpv_kmp_render.so is linked for API 26, above the AAR's minSdk 21"), check(21))
    }

    @Test
    fun packagingCopiesOnlyCompleteAbis() {
        val root = root()
        completeAbi(root, "arm64-v8a", is64 = true, align = 16384)
        completeAbi(root, "x86", is64 = false, align = 4096)
        File(root, "x86/libmpv.so").delete()
        val out = root()
        val warnings = AndroidNativeChecks.packageNatives(root, Core.files, out)
        assertEquals(Core.files.sorted(), File(out, "lib/arm64-v8a").list()!!.sorted())
        assertTrue(!File(out, "lib/x86").exists())
        assertEquals(
            listOf(
                "armeabi-v7a has none of the libraries, so the jar carries no armeabi-v7a libraries",
                "x86_64 has none of the libraries, so the jar carries no x86_64 libraries",
                "x86 lacks libmpv.so, so the jar carries no x86 libraries",
            ),
            warnings,
        )
    }

    @Test
    fun requiredAbisComeFromTheEnvironment() {
        assertEquals(AndroidNativeChecks.ABIS, AndroidNativeChecks.requiredAbis(null))
        assertEquals(AndroidNativeChecks.ABIS, AndroidNativeChecks.requiredAbis(" "))
        assertEquals(listOf("arm64-v8a", "x86_64"), AndroidNativeChecks.requiredAbis("arm64-v8a, x86_64,"))
    }
}
