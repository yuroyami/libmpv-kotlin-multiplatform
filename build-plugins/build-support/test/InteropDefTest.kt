package io.github.yuroyami.libmpv.buildtools

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InteropDefTest {
    private val headers = File("/repo/libmpv-kmp-native/native/include")

    private companion object {
        const val HELPER = "static inline int mpv_kmp_answer(void) { return 42; }\n"
    }

    private fun common(def: String) {
        assertTrue("package = io.github.yuroyami.libmpv.cinterop" in def)
        assertTrue("headers = mpv/client.h mpv/render.h mpv/render_gl.h mpv/stream_cb.h" in def.lines())
        assertTrue("headerFilter = mpv/client.h mpv/render.h mpv/render_gl.h mpv/stream_cb.h" in def.lines())
        assertTrue("compilerOpts = -I/repo/libmpv-kmp-native/native/include" in def)
    }

    @Test
    fun aPrefixTreeEmbedsItsArchives() {
        val def = renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.Prefix(LinkLine(listOf("/t/lib"), listOf("libmpv.a", "libavcodec.a"), listOf("-lz", "-framework", "CoreAudio"))))
        common(def)
        assertTrue("# libmpv-kmp-source: prefix" in def)
        assertTrue("staticLibraries = libmpv.a libavcodec.a" in def)
        assertTrue("libraryPaths = /t/lib" in def)
        assertTrue("linkerOpts = -lz -framework CoreAudio" in def)
    }

    @Test
    fun devModeLinksHomebrewsMpv() {
        val def = renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.Dev("/opt/homebrew"))
        common(def)
        assertTrue("# libmpv-kmp-source: dev" in def)
        assertTrue("linkerOpts = -L/opt/homebrew/lib -lmpv" in def)
    }

    @Test
    fun windowsBindsTheImportLibraryOfTheDll() {
        val tree = createTempDirectory().toFile()
        assertEquals(InteropSource.HeadersOnly, interopSource("mingw_x64", tree, "/opt/homebrew"))
        tree.resolve("lib").mkdirs()
        tree.resolve("lib/libmpv.dll.a").writeText("")
        val def = renderInteropDef(headers, renderHelper = HELPER, source = interopSource("mingw_x64", tree, "/opt/homebrew"))
        common(def)
        assertTrue("staticLibraries = libmpv.dll.a" in def.lines())
        assertTrue("libraryPaths = ${tree.resolve("lib").path}" in def.lines())
    }

    @Test
    fun headersOnlyLinksNothing() {
        val def = renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.HeadersOnly)
        common(def)
        assertTrue("# libmpv-kmp-source: headers-only" in def)
        assertTrue("linkerOpts" !in def && "staticLibraries" !in def)
    }

    @Test
    fun aPthreadFlagIsDroppedBecauseLdRejectsIt() {
        val def = renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.Prefix(LinkLine(listOf("/t/lib"), listOf("libmpv.a"), listOf("-pthread", "-lz", "-pthread", "-framework", "CoreAudio"))))
        assertTrue("linkerOpts = -lz -framework CoreAudio" in def.lines())
    }

    @Test
    fun theRenderHelperIsTheCodeSectionAfterEverySetting() {
        val def = renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.Dev("/opt/homebrew"))
        val lines = def.lines()
        val separator = lines.indexOf("---")
        assertTrue(separator > 0, "no code section in:\n$def")
        assertEquals(HELPER, lines.drop(separator + 1).joinToString("\n"))
        assertTrue(lines.take(separator).any { it.startsWith("linkerOpts") }, "a setting after the code section is read as C")
    }

    @Test
    fun onlyPrefixDefsPassTheReleaseCheck() {
        val dir = createTempDirectory().toFile()
        val prefix = dir.resolve("a.def").apply { writeText(renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.Prefix(LinkLine(emptyList(), emptyList(), emptyList())))) }
        val dev = dir.resolve("b.def").apply { writeText(renderInteropDef(headers, renderHelper = HELPER, source = InteropSource.Dev("/opt/homebrew"))) }
        assertEquals(listOf(dev), nonReleaseInteropDefs(listOf(prefix, dev)))
    }
}
