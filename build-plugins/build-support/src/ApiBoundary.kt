package io.github.yuroyami.libmpv.buildtools

/**
 * Finds implementation declarations in the committed API dumps (JVM, Android and klib), so a seam cannot become
 * public again by accident. The tier 1 gate runs this check through the build-support tests.
 */
object ApiBoundary {
    /** A type that must not show up anywhere in a dump, or one property of a type when [property] is set. */
    data class Hidden(val type: String, val property: String? = null)

    /** The seams of the libraries, in dotted form (`io.github.yuroyami.libmpv.NodeCodec`). */
    val hidden: List<Hidden> = listOf(
        Hidden("io.github.yuroyami.libmpv.NodeCodec"),
        Hidden("io.github.yuroyami.libmpv.MpvCommands", property = "all"),
        Hidden("io.github.yuroyami.libmpv.view.MpvOptions.OptionSink"),
    )

    /** Folders that hold no module, or only build output and dependency checkouts. */
    private val skipped = setOf("build", ".git", ".kotlin", "buildscripts", "node_modules")

    /**
     * Every committed dump: each `.api` file inside the `api` folder of a module, at any depth below it.
     * The walk does not follow symbolic links.
     */
    fun committedDumps(root: java.io.File): List<java.io.File> =
        root.walkTopDown()
            .onEnter { it == root || it.name !in skipped && !java.nio.file.Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile && it.extension == "api" && it.relativeTo(root).invariantSeparatorsPath.contains("/api/") }
            .sortedBy { it.path }
            .toList()

    private val jvmClass = Regex("""^public .*class (\S+) """)

    /** One line per hidden declaration that [dump] lists. Empty when the dump keeps every seam out. */
    fun leaks(dump: String, hidden: List<Hidden> = ApiBoundary.hidden): List<String> {
        val found = mutableListOf<String>()
        var owner = ""
        for (raw in dump.lines()) {
            // JVM dumps write io/github/x/A$B, klib dumps io.github.x/A.B; both become io.github.x.A.B.
            val line = raw.replace('/', '.').replace('$', '.')
            jvmClass.find(line)?.let { owner = it.groupValues[1] }
            for (h in hidden) {
                val leak = if (h.property == null) {
                    Regex(Regex.escape(h.type) + """(?![A-Za-z0-9_])""").containsMatchIn(line)
                } else {
                    val getter = "get" + h.property.replaceFirstChar { it.uppercase() }
                    line.contains("${h.type}.${h.property}|") || (owner == h.type && line.contains(" $getter ("))
                }
                if (leak) found += "${h.type}${h.property?.let { ".$it" } ?: ""}: ${raw.trim()}"
            }
        }
        return found
    }
}
