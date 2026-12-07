package io.github.yuroyami.libmpv.buildtools

/** Reads declarations out of a JVM API dump, the `.api` file under `api/jvm/`. */
object ApiDump {
    private val classLine = Regex("""^public .*class (\S+) """)

    /** The members of [owner] (slash form, `io/github/yuroyami/libmpv/Mpv`), one dump line each. */
    fun members(dump: String, owner: String): List<String> {
        var current = ""
        val found = mutableListOf<String>()
        for (line in dump.lines()) {
            classLine.find(line)?.let { current = it.groupValues[1]; return@let }
            if (current == owner && line.startsWith("\t")) found += line.trim()
        }
        return found
    }

    /** The class that the getter [getter] of [owner] returns, in slash form, or null when the dump has no such getter. */
    fun returnType(dump: String, owner: String, getter: String): String? =
        members(dump, owner).firstNotNullOfOrNull { Regex("""fun $getter \(\)L([^;]+);""").find(it)?.groupValues?.get(1) }
}
