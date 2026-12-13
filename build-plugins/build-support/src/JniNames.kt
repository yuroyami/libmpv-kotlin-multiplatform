package io.github.yuroyami.libmpv.buildtools

/**
 * The JNI symbol names that the `external fun` declarations of a Kotlin source file make the JVM
 * look up. The declarations must sit in a top-level class or object and have no overloads, which is
 * how the binding writes them.
 */
object JniNames {
    private val PACKAGE = Regex("""^\s*package\s+([\w.]+)""", RegexOption.MULTILINE)
    private val HOLDER = Regex(
        """^\s*(?:(?:public|internal|private|actual|expect|data|abstract|open|sealed)\s+)*(?:object|class)\s+(\w+)""",
        RegexOption.MULTILINE,
    )
    private val EXTERNAL = Regex("""\bexternal\s+fun\s+(\w+)""")

    /** `Java_<package and class>_<method>` for every `external fun` in [source], in source order. */
    fun declared(source: String): List<String> {
        val pkg = PACKAGE.find(source)?.groupValues?.get(1).orEmpty()
        val holders = HOLDER.findAll(source).toList()
        return EXTERNAL.findAll(source).map { fn ->
            val holder = holders.lastOrNull { it.range.first < fn.range.first }
                ?: error("external fun ${fn.groupValues[1]} is outside a class or object")
            val className = if (pkg.isEmpty()) holder.groupValues[1] else "$pkg.${holder.groupValues[1]}"
            "Java_${mangle(className)}_${mangle(fn.groupValues[1])}"
        }.toList()
    }

    /** The JNI short-name escape: `_` is `_1`, a dot is `_`, any other character outside [A-Za-z0-9] is `_0xxxx`. */
    fun mangle(name: String): String = buildString {
        for (c in name) {
            when {
                c == '.' || c == '/' -> append('_')
                c == '_' -> append("_1")
                c == ';' -> append("_2")
                c == '[' -> append("_3")
                c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' -> append(c)
                else -> append("_0").append("%04x".format(c.code))
            }
        }
    }
}
