package io.github.yuroyami.libmpv.jni

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** GraalVM native-image drops what its metadata does not name, so the metadata has to follow the C++ code and the loader. */
class NativeImageMetadataTest {
    private val metadata = assertNotNull(
        javaClass.getResource("/META-INF/native-image/io.github.yuroyami/libmpv-kmp-native/reachability-metadata.json"),
    ).readText()

    private val sources: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { it.resolve("libmpv-kmp-native/native/jni") }.first { it.isDirectory }
        .listFiles { file -> file.extension == "cpp" && !file.name.endsWith("_android.cpp") }!!
        .joinToString("\n") { it.readText() }

    private fun names(text: String, pattern: String): Set<String> = Regex(pattern).findAll(text).map { it.groupValues[1] }.toSet()

    @Test
    fun everyClassTheNativeCodeLooksUpIsNamed() {
        val inCode = names(sources, """FindClass\("([^"]+)"\)""").map { it.replace('/', '.') }.toSet()
        assertTrue(inCode.isNotEmpty())
        assertEquals(inCode, names(metadata, """"type": "([^"]+)""""))
    }

    @Test
    fun everyMethodTheNativeCodeLooksUpIsNamed() {
        val inCode = names(sources, """GetMethodID\([^,]+, "([^"]+)"""")
        assertTrue(inCode.isNotEmpty())
        assertEquals(inCode, names(metadata, """"name": "([^"]+)""""))
    }

    @Test
    fun theBundledLibrariesAreNamed() {
        assertEquals(setOf("${JniLibrary.RESOURCE_ROOT}/**"), names(metadata, """"glob": "([^"]+)""""))
    }
}
