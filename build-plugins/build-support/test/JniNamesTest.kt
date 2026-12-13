package io.github.yuroyami.libmpv.buildtools

import kotlin.test.Test
import kotlin.test.assertEquals

class JniNamesTest {

    @Test
    fun theNamesCarryThePackageAndTheHoldingObject() {
        val source = """
            package io.github.yuroyami.libmpv.jni

            // The C++ finds these functions by their JNI names, so the class name and package stay fixed.
            public actual object MpvNative {
                public actual external fun create(): Long
                @JvmStatic internal external fun setOptionString(handle: Long, name: String): Int
            }
        """.trimIndent()
        assertEquals(
            listOf(
                "Java_io_github_yuroyami_libmpv_jni_MpvNative_create",
                "Java_io_github_yuroyami_libmpv_jni_MpvNative_setOptionString",
            ),
            JniNames.declared(source),
        )
    }

    @Test
    fun underscoresAndOtherCharactersAreEscaped() {
        assertEquals("a_1b", JniNames.mangle("a_b"))
        assertEquals("pkg_Cls", JniNames.mangle("pkg.Cls"))
        assertEquals("x_000e9", JniNames.mangle("xé"))
    }

    /** The binding's real declarations, so a parsing slip shows here and not as a failed release. */
    @Test
    fun theRepositorySourcesDeclareTheirFunctions() {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .first { java.io.File(it, "libmpv-kmp-native").isDirectory }
        val core = java.io.File(root, "libmpv-kmp-native/src@jvmAndAndroid/io/github/yuroyami/libmpv/jni/MpvNative.jvmAndAndroid.kt")
        val names = JniNames.declared(core.readText())
        assertEquals(core.readText().split("external fun").size - 1, names.size)
        assertEquals(true, "Java_io_github_yuroyami_libmpv_jni_MpvNative_create" in names)
    }
}
