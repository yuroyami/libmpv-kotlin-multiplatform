package io.github.yuroyami.libmpv

/** What mpv's `command-list` says about one command, read raw so the check does not trust the library's own types. */
internal class CommandSchema(node: MpvNode) {
    class Arg(node: MpvNode) {
        private val map = node.asMap()!!
        val name: String = map["name"]!!.asString()!!
        val type: String = map["type"]!!.asString()!!
        val required: Boolean = map["optional"]?.asBoolean() != true && "default-value" !in map
        val choices: Set<String>? = map["choices"]?.asList()?.mapNotNull { it.asString() }?.toSet()

        /** Why mpv would refuse [value] here, or null. */
        fun refuses(value: MpvNode): String? = when (type) {
            "Integer", "Integer64" -> "an integer".takeIf { value !is MpvNode.Int64 }
            "Double", "Float" -> "a number".takeIf { value !is MpvNode.Dbl && value !is MpvNode.Int64 }
            "Time" -> "a time or no".takeIf { value !is MpvNode.Dbl && value != MpvNode.Str("no") }
            "Flag" -> "a flag".takeIf { value !is MpvNode.Flag }
            "String" -> "a string".takeIf { value !is MpvNode.Str }
            "Key/value list" -> "a map".takeIf { value !is MpvNode.Dict }
            "up|down" -> "up or down".takeIf { value != MpvNode.Str("up") && value != MpvNode.Str("down") }
            "Choice" -> "one of $choices".takeIf { (value as? MpvNode.Str)?.value.orEmpty() !in choices!! && value !is MpvNode.Int64 }
            "Flags" -> "some of $choices".takeIf { (value as? MpvNode.Str)?.value?.split('+')?.all { it in choices!! } != true }
            else -> "nothing this test knows: type $type"
        }
    }

    private val map = node.asMap()!!
    val name: String = map["name"]!!.asString()!!
    val args: List<Arg> = map["args"]!!.asList()!!.map(::Arg)
    private val vararg = map["vararg"]?.asBoolean() == true

    /** The arguments of [command] by mpv's own names. */
    fun given(command: MpvCommand): Map<String, MpvNode> {
        val named = command.toNode().asMap()
        if (named != null) return named - "name"
        return command.args.drop(1).withIndex().associate { (i, v) -> (args.getOrNull(i)?.name ?: "extra$i") to v }
    }

    /** Everything about [command] that mpv would refuse. */
    fun problems(command: MpvCommand): List<String> {
        val given = given(command)
        val byName = args.associateBy { it.name }
        val wrong = given.mapNotNull { (key, value) ->
            val arg = byName[key] ?: if (vararg) args.last() else return@mapNotNull "$name: mpv has no argument $key"
            arg.refuses(value)?.let { "$name: $key takes $it, not $value" }
        }
        return wrong + args.filter { it.required && it.name !in given && !vararg }.map { "$name: ${it.name} is missing" }
    }
}

/**
 * Calls that together give every argument of the catalog, with every value of each enum. A string argument is
 * filled with mpv's own name for it, so two swapped strings show up.
 */
internal object CommandCalls {
    val all: List<MpvCommand> = with(MpvCommands) {
        buildList {
            addAll(all.map { it.second() })
            for (m in LoadFileMode.entries) add(loadFile("url", m, 1, mapOf("start" to "1")))
            for (m in LoadListMode.entries) add(loadList("url", m, 1))
            for (m in SeekMode.entries) for (p in SeekPrecision.entries) add(seek(1.0, m, p))
            for (m in RevertSeekMode.entries) add(revertSeek(m))
            for (m in FrameStepMode.entries) add(frameStep(2, m))
            add(stop(keepPlaylist = true)); add(quit(1)); add(quitWatchLater(1))
            add(set("name", MpvNode.Str("value"))); add(del("name")); add(add("name", 2.0)); add(multiply("name", 2.0))
            for (d in CycleDirection.entries) add(cycle("name", d))
            add(cycleValues("speed", listOf(MpvNode.Dbl(1.0)), reverse = true))
            for (m in ScreenshotMode.entries) {
                add(screenshot(m, eachFrame = true)); add(screenshotToFile("filename", m))
                for (f in ScreenshotRawFormat.entries) add(screenshotRaw(m, f))
            }
            for (m in PlaylistNextMode.entries) { add(playlistNext(m)); add(playlistPrev(m)) }
            for (i in listOf(PlaylistIndex.At(1), PlaylistIndex.None)) add(playlistPlayIndex(i, preserveOptions = true))
            add(playlistRemove(PlaylistIndex.At(1)))
            for (m in SubAddMode.entries) {
                add(subAdd("url", m, "title", "lang")); add(audioAdd("url", m, "title", "lang")); add(videoAdd("url", m, "title", "lang", albumArt = true))
            }
            // A missing middle argument, which switches to named arguments.
            add(subAdd("url", lang = "lang")); add(videoAdd("url", albumArt = false)); add(loadFile("url", options = mapOf("start" to "1")))
            add(showText("text", level = 1)); add(showText("text", 100, 1))
            for (f in listOf(::subRemove, ::subReload, ::audioRemove, ::audioReload, ::videoRemove, ::videoReload)) add(f(1))
            for (s in SubtitleSlot.entries) { add(subStep(1, s)); add(subSeek(-1, s)) }
            for (m in RescanMode.entries) add(rescanExternalFiles(m))
            add(expandText("text")); add(expandPath("text")); add(printText("text")); add(escapeAss("text"))
            for (f in OsdOverlayFormat.entries) add(osdOverlay(1, f, "data", 10, 20, 1, hidden = true, computeBounds = true))
            add(deleteWatchLaterConfig("filename"))
            add(keypress("name", 2.0)); add(keydown("name")); add(keyup("name")); add(keybind("name", "cmd", "comment"))
            for (o in FilterOperation.entries) { add(af(o, "value")); add(vf(o, "value")) }
            add(afCommand("label", "command", "argument", "target")); add(vfCommand("label", "command", "argument", "target"))
            add(scriptMessageTo("target", "args", "args")); add(scriptBinding("name", "arg"))
            for (m in ApplyProfileMode.entries) add(applyProfile("name", m))
            add(loadScript("filename")); add(loadConfigFile("filename")); add(loadInputConf("filename"))
            for (o in ChangeListOp.entries) add(changeList("name", o, "value"))
            add(dumpCache(null, null, "filename")); add(dumpCache(1.0, 2.0, "filename")); add(abLoopDumpCache("filename"))
        }
    }

    /** Arguments of mpv that the catalog leaves out on purpose: mpv keeps them for old scripts only. */
    val leftOut: Set<String> = setOf("seek legacy", "screenshot legacy")

    /** Strings that hold a value of an enum, so they do not carry mpv's name of the argument. */
    val enumStrings: Set<String> = setOf("af operation", "vf operation", "change-list operation")
}
