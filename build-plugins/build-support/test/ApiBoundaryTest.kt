package io.github.yuroyami.libmpv.buildtools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApiBoundaryTest {
    @Test
    fun aHiddenTypeInAJvmOrKlibDumpIsFound() {
        val jvm = "public final class io/github/yuroyami/libmpv/NodeCodec\$ResultEnvelope {\n}\n"
        val klib = "final object io.github.yuroyami.libmpv/NodeCodec { // io.github.yuroyami.libmpv/NodeCodec|null[0]\n"
        assertEquals(1, ApiBoundary.leaks(jvm).size)
        assertEquals(1, ApiBoundary.leaks(klib).size)
        assertEquals(emptyList(), ApiBoundary.leaks("public final class io/github/yuroyami/libmpv/NodeCodecs {\n"))
    }

    @Test
    fun aHiddenPropertyIsFoundOnlyOnItsOwnType() {
        val jvm = """
            public final class io/github/yuroyami/libmpv/MpvCommands {
            	public final fun getAll ()Ljava/util/List;
            }
            public final class io/github/yuroyami/libmpv/MpvProperties {
            	public final fun getAll ()Ljava/util/List;
            }
        """.trimIndent()
        assertEquals(listOf("io.github.yuroyami.libmpv.MpvCommands.all: public final fun getAll ()Ljava/util/List;"), ApiBoundary.leaks(jvm))
        val klib = "    final val all // io.github.yuroyami.libmpv/MpvCommands.all|{}all[0]\n    final val all // io.github.yuroyami.libmpv/MpvProperties.all|{}all[0]\n"
        assertEquals(1, ApiBoundary.leaks(klib).size)
    }

    @Test
    fun theCommittedDumpsKeepTheSeamsOut() {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { it.resolve("buildscripts/include/depinfo.sh").exists() }
        val dumps = ApiBoundary.committedDumps(root)
        // Every module with a public API has a JVM or Android dump, so finding none means the walk broke.
        assertTrue(dumps.any { it.path.endsWith("libmpv-kmp/api/jvm/libmpv-kmp.api") }, "no dump found under $root: $dumps")
        assertTrue(dumps.any { it.name.endsWith(".klib.api") }, "no klib dump found: $dumps")
        val leaks = dumps.flatMap { f -> ApiBoundary.leaks(f.readText()).map { "${f.relativeTo(root)}: $it" } }
        assertEquals(emptyList(), leaks)
    }

    @Test
    fun theWalkFindsDumpsAtAnyDepthAndSkipsBuildOutput() {
        val root = kotlin.io.path.createTempDirectory("api-walk").toFile()
        try {
            fun touch(path: String) = root.resolve(path).apply { parentFile.mkdirs(); writeText("") }
            touch("a/api/jvm/a.api"); touch("a/api/a.klib.api"); touch("b/api/android/b.api")
            touch("a/build/api/jvm/a.api"); touch("a/src/a.api"); touch("buildscripts/x/api/x.api")
            assertEquals(
                listOf("a/api/a.klib.api", "a/api/jvm/a.api", "b/api/android/b.api"),
                ApiBoundary.committedDumps(root).map { it.relativeTo(root).invariantSeparatorsPath },
            )
        } finally { root.deleteRecursively() }
    }
}
