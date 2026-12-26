package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every argument of the command catalog against mpv's own `command-list`. Runs only against the pinned mpv. */
class MpvCommandSchemaTest {
    private fun withSchemas(block: (Map<String, CommandSchema>) -> Unit) {
        val mpv = startPinnedCore() ?: return
        mpv.use { block(it.getNode("command-list").getOrThrow().asList()!!.map(::CommandSchema).associateBy { s -> s.name }) }
    }

    private fun MpvCommand.name(): String = args.firstOrNull()?.asString() ?: toNode().asMap()!!["name"]!!.asString()!!

    @Test
    fun mpvAcceptsEveryArgument() = withSchemas { schemas ->
        val problems = CommandCalls.all.flatMap { schemas.getValue(it.name()).problems(it) }
        assertTrue(problems.isEmpty(), problems.distinct().joinToString("\n"))
    }

    @Test
    fun theCatalogReachesEveryArgument() = withSchemas { schemas ->
        val calls = CommandCalls.all.groupBy { it.name() }
        assertEquals(MpvCommands.all.map { it.first }.toSet(), calls.keys)
        val missing = calls.flatMap { (name, group) ->
            val schema = schemas.getValue(name)
            val given = group.flatMap { schema.given(it).keys }.toSet()
            schema.args.map { "$name ${it.name}" }.filter { it.substringAfter(' ') !in given }
        }
        assertEquals(CommandCalls.leftOut, missing.toSet())
    }

    /** The calls fill each string with mpv's name for the argument, so a string in the wrong place shows. */
    @Test
    fun everyStringSitsInItsOwnArgument() = withSchemas { schemas ->
        val fromSamples = MpvCommands.all.size
        val varargs = setOf("cycle-values", "script-message", "script-message-to")
        val problems = CommandCalls.all.drop(fromSamples).filter { it.name() !in varargs }.flatMap { call ->
            val schema = schemas.getValue(call.name())
            val types = schema.args.associate { it.name to it.type }
            schema.given(call).filter { (key, value) ->
                types[key] == "String" && "${call.name()} $key" !in CommandCalls.enumStrings && value != MpvNode.Str(key)
            }.map { (key, value) -> "${call.name()}: $key got $value" }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /** The check itself has to notice a builder that went wrong, though its command name still exists. */
    @Test
    fun aMalformedCommandIsRefused() = withSchemas { schemas ->
        fun refused(name: String, vararg args: Any?) = assertTrue(
            schemas.getValue(name).problems(MpvCommand(listOf(name, *args).map(MpvNode::of))).isNotEmpty(), "$name ${args.toList()} passed",
        )
        refused("seek", "ten")
        refused("seek", 10.0, "sideways")
        refused("sub-add", "a.srt", "Title", "select")
        refused("dump-cache", 0.0, 1.0)
        refused("keybind", "a", "ignore", "comment", "extra")
        refused("screenshot-raw", "video", "jpeg")
    }

    /** mpv answers INVALID_PARAMETER for arguments it cannot parse, and COMMAND for a command that ran and failed. */
    @Test
    fun mpvParsesTheOptionalArguments() {
        val mpv = startPinnedCore() ?: return
        mpv.use {
            assertEquals(MpvError.INVALID_PARAMETER, (it.command(MpvCommand.of("dump-cache", "soon", "no", "x")) as MpvResult.Fail).error)
            for (call in listOf(MpvCommands.dumpCache(null, null, "x"), MpvCommands.dumpCache(1.0, null, "x"), MpvCommands.scriptBinding("none/none", "arg"))) {
                val error = (it.command(call) as? MpvResult.Fail)?.error
                assertTrue(error == null || error == MpvError.COMMAND, "$call: $error")
            }
            it.command(MpvCommands.keybind("F9", "ignore", "does nothing")).getOrThrow()
            val binding = it[MpvProperties.InputBindings].getOrThrow().asList()!!.map { b -> b.asMap()!! }.last { b -> b["key"]?.asString() == "F9" }
            assertEquals("does nothing", binding["comment"]?.asString())
        }
    }
}
