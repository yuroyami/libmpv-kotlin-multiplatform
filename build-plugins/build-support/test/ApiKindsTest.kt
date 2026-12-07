package io.github.yuroyami.libmpv.buildtools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The JVM dump of libmpv-kmp declares each catalog key with the class of its kind, so the compiler can reject a wrong call. */
class ApiKindsTest {
    private val dump: String by lazy {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { it.resolve("buildscripts/include/depinfo.sh").exists() }
        root.resolve("libmpv-kmp/api/jvm/libmpv-kmp.api").readText()
    }
    private val pkg = "io/github/yuroyami/libmpv"

    @Test
    fun eachKindOfKeyHasItsOwnDeclaredClass() {
        val expected = mapOf(
            "getTrackList" to "$pkg/MpvReadOnlyProperty",
            "getDuration" to "$pkg/MpvReadOnlyProperty",
            "getTimePos" to "$pkg/MpvRuntimeProperty",
            "getPlaylistPos" to "$pkg/MpvRuntimeProperty",
            "getProfile" to "$pkg/MpvWriteOnlyProperty",
            "getPause" to "$pkg/MpvProperty",
        )
        assertEquals(expected, expected.mapValues { (getter, _) -> ApiDump.returnType(dump, "$pkg/MpvProperties", getter) })
    }

    @Test
    fun mpvTakesTheCapabilityOfEachCall() {
        val members = ApiDump.members(dump, "$pkg/Mpv")
        for (call in listOf(
            "fun get (L$pkg/MpvReadable;)",
            "fun set (L$pkg/MpvWritable;Ljava/lang/Object;)",
            "fun setOption (L$pkg/MpvOption;Ljava/lang/Object;)",
            "fun observe (L$pkg/MpvReadable;)",
        )) assertTrue(members.any { call in it }, "Mpv has no $call")
    }

    @Test
    fun aMemberIsFoundOnlyUnderItsOwnClass() {
        val sample = "public final class a/B {\n\tpublic final fun getX ()La/C;\n}\npublic final class a/D {\n\tpublic final fun getX ()La/E;\n}\n"
        assertEquals("a/E", ApiDump.returnType(sample, "a/D", "getX"))
        assertEquals(null, ApiDump.returnType(sample, "a/B", "getY"))
    }
}
