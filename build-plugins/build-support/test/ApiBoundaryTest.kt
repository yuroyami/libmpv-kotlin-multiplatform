package io.github.yuroyami.libmpv.buildtools

import kotlin.test.Test
import kotlin.test.assertEquals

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
        val leaks = ApiBoundary.dumps.map { root.resolve(it) }.filter { it.exists() }.flatMap { f -> ApiBoundary.leaks(f.readText()).map { "${f.name}: $it" } }
        assertEquals(emptyList(), leaks)
    }
}
