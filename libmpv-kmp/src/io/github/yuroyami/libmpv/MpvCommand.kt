package io.github.yuroyami.libmpv

/**
 * One mpv command, in the node form `mpv_command_node` takes: a list with the command name first,
 * or a map of named arguments with the command under `name`.
 */
public open class MpvCommand internal constructor(private val node: MpvNode) {
    /** A positional command: the command name first, then its arguments. */
    public constructor(args: List<MpvNode>) : this(MpvNode.Arr(args))

    /** The positional arguments, command name first. Empty for a command with named arguments. */
    public val args: List<MpvNode> get() = (node as? MpvNode.Arr)?.values.orEmpty()

    /** The command as the node that mpv takes. */
    public fun toNode(): MpvNode = node
    /** A short text for logs. */
    override fun toString(): String = "MpvCommand(${(node as? MpvNode.Arr)?.values?.joinToString(" ") ?: node})"

    /** Builds commands that [MpvCommands] does not have. */
    public companion object {
        /** A command from plain texts. The first one is its name. */
        public fun of(vararg args: String): MpvCommand = MpvCommand(args.map { MpvNode.Str(it) })

        /** A command with named arguments. mpv fills in every argument left out, wherever it sits; nulls are left out. */
        public fun named(name: String, vararg args: Pair<String, Any?>): MpvCommand = MpvCommand(
            MpvNode.Dict(
                buildMap {
                    put("name", MpvNode.Str(name))
                    for ((key, value) in args) if (value != null) put(key, MpvNode.of(value))
                },
            ),
        )

        /** A positional command. Trailing nulls are left out; a null in the middle would shift the rest, so it throws. */
        internal fun build(vararg parts: Any?): MpvTypedCommand<Unit> {
            val present = parts.indexOfLast { it != null } + 1
            require(parts.take(present).none { it == null }) { "null in the middle of ${parts.toList()}; use buildNamed" }
            return MpvCommand(parts.take(present).map { MpvNode.of(it) }).returning(NoResult)
        }

        /** Positional while nothing in the middle is missing, named otherwise. The keys are mpv's own argument names. */
        internal fun buildNamed(name: String, vararg args: Pair<String, Any?>): MpvTypedCommand<Unit> {
            val present = args.indexOfLast { it.second != null } + 1
            if (args.take(present).any { it.second == null }) return named(name, *args).returning(NoResult)
            return MpvCommand(listOf(MpvNode.Str(name)) + args.take(present).map { MpvNode.of(it.second) }).returning(NoResult)
        }
    }
}

/**
 * A command that knows what mpv answers: [Mpv.command] and [Mpv.commandAsync] return a [T] for it, not a raw [MpvNode].
 * Every command of [MpvCommands] is one. Give a command of your own a [decoder], such as one of [MpvCodecs]:
 *
 * ```kotlin
 * mpv.command(MpvTypedCommand(MpvCommand.of("normalize-path", path), MpvCodecs.Str))
 * ```
 */
public class MpvTypedCommand<out T>(command: MpvCommand, private val decoder: MpvDecoder<T>) : MpvCommand(command.toNode()) {
    /** The decoded answer. A shape the decoder rejects is a [MpvResult.Fail] that names the command. */
    internal fun decode(result: MpvResult<MpvNode>): MpvResult<T> = when (result) {
        is MpvResult.Fail -> result
        is MpvResult.Ok -> try {
            MpvResult.Ok(decoder.decode(result.value))
        } catch (e: IllegalArgumentException) {
            MpvResult.Fail(MpvError.PROPERTY_FORMAT, "$this: ${e.message}")
        }
    }
}

internal fun <T> MpvCommand.returning(decoder: MpvDecoder<T>): MpvTypedCommand<T> = MpvTypedCommand(this, decoder)
