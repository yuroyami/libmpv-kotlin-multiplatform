package io.github.yuroyami.libmpv

/** A value mpv writes as one of a fixed set of strings. Every enum in the catalogs implements it. */
public interface MpvChoice {
    /** The name of the value in mpv. */
    public val mpvName: String
}

/** Turns the node mpv sends into a Kotlin value. */
public fun interface MpvDecoder<out T> {
    /** Throws [IllegalArgumentException] naming the expected and the actual shape. */
    public fun decode(node: MpvNode): T
}

/** Turns a Kotlin value into the node mpv takes. */
public fun interface MpvEncoder<in T> {
    /** The node that mpv stores for [value]. */
    public fun encode(value: T): MpvNode
}

/** Converts between a Kotlin value and its node form. */
public interface MpvCodec<T> : MpvDecoder<T>, MpvEncoder<T> {
    override fun encode(value: T): MpvNode
    /** Throws [IllegalArgumentException] naming the expected and the actual shape. */
    override fun decode(node: MpvNode): T
}

/** The name of an mpv property or option. */
public interface MpvKey {
    /** The name of the property in mpv. */
    public val name: String
}

/** A key that [Mpv.get], [Mpv.getAsync] and [Mpv.observe] take. */
public interface MpvReadable<out T> : MpvKey, MpvDecoder<T>

/** A key that [Mpv.set] and [Mpv.setAsync] take. */
public interface MpvWritable<in T> : MpvKey, MpvEncoder<T>

/** A key that [Mpv.setOption] takes before [Mpv.initialize]. Every option is also writable as a property. */
public interface MpvOption<in T> : MpvWritable<T>

/**
 * A key for an mpv option, with the type mpv gives it. Options are properties with the same name
 * (set before [Mpv.initialize] through [Mpv.setOption], after it through [Mpv.set]), so one key
 * serves both. A property that is not an option is an [MpvRuntimeProperty] or an [MpvReadOnlyProperty].
 */
public sealed class MpvProperty<T>(override val name: String) : MpvCodec<T>, MpvReadable<T>, MpvOption<T> {
    protected fun mismatch(expected: String, node: MpvNode): Nothing =
        throw IllegalArgumentException("$name: expected $expected, mpv answered ${node::class.simpleName}($node)")

    /** An option that is on or off. */
    public class Flag(name: String) : MpvProperty<Boolean>(name) {
        override fun encode(value: Boolean): MpvNode = MpvNode.Flag(value)
        override fun decode(node: MpvNode): Boolean = node.asBoolean() ?: mismatch("Boolean", node)
    }

    /** An option with a whole number. */
    public class Int64(name: String) : MpvProperty<Long>(name) {
        override fun encode(value: Long): MpvNode = MpvNode.Int64(value)
        override fun decode(node: MpvNode): Long = node.asLong() ?: mismatch("Long", node)
    }

    /** An option with a decimal number. */
    public class Dbl(name: String) : MpvProperty<Double>(name) {
        override fun encode(value: Double): MpvNode = MpvNode.Dbl(value)
        override fun decode(node: MpvNode): Double = node.asDouble() ?: mismatch("Double", node)
    }

    /** An option with a text. */
    public class Str(name: String) : MpvProperty<String>(name) {
        override fun encode(value: String): MpvNode = MpvNode.Str(value)
        override fun decode(node: MpvNode): String = node.asString() ?: mismatch("String", node)
    }

    /** An option whose value is a node, for a type this library does not name. */
    public class Node(name: String) : MpvProperty<MpvNode>(name) {
        override fun encode(value: MpvNode): MpvNode = value
        override fun decode(node: MpvNode): MpvNode = node
    }

    /**
     * An option with a fixed set of [values].
     *
     * @property values Every value of the option.
     */
    public class Choice<E>(name: String, public val values: List<E>) : MpvProperty<E>(name) where E : Enum<E>, E : MpvChoice {
        override fun encode(value: E): MpvNode = MpvNode.Str(value.mpvName)
        override fun decode(node: MpvNode): E {
            val text = node.asString() ?: mismatch("one of ${values.map { it.mpvName }}", node)
            return values.firstOrNull { it.mpvName == text } ?: mismatch("one of ${values.map { it.mpvName }}", node)
        }
    }

    /** An option that [codec] converts. */
    public class Typed<T>(name: String, private val codec: MpvCodec<T>) : MpvProperty<T>(name) {
        override fun encode(value: T): MpvNode = codec.encode(value)
        override fun decode(node: MpvNode): T = decodeNamed(name, codec, node)
    }

    /** A short text for logs. */
    override fun toString(): String = "MpvProperty($name)"
}

/** A property that mpv only reports, such as `track-list`. [Mpv.set] and [Mpv.setOption] do not take it. */
public class MpvReadOnlyProperty<T>(override val name: String, private val decoder: MpvDecoder<T>) : MpvReadable<T> {
    override fun decode(node: MpvNode): T = decodeNamed(name, decoder, node)
    /** A short text for logs. */
    override fun toString(): String = "MpvReadOnlyProperty($name)"
}

/**
 * A property that a running core takes but that is not an option, such as `time-pos`.
 * [Mpv.setOption] does not take it.
 */
public class MpvRuntimeProperty<T>(override val name: String, private val codec: MpvCodec<T>) : MpvReadable<T>, MpvWritable<T> {
    override fun encode(value: T): MpvNode = codec.encode(value)
    override fun decode(node: MpvNode): T = decodeNamed(name, codec, node)
    /** A short text for logs. */
    override fun toString(): String = "MpvRuntimeProperty($name)"
}

/** An option that mpv applies but has no value to read back, such as `profile`. [Mpv.get] does not take it. */
public class MpvWriteOnlyProperty<T>(override val name: String, private val encoder: MpvEncoder<T>) : MpvOption<T> {
    override fun encode(value: T): MpvNode = encoder.encode(value)
    /** A short text for logs. */
    override fun toString(): String = "MpvWriteOnlyProperty($name)"
}

/** The codecs of mpv's plain node types, for keys an app declares itself. */
public object MpvCodecs {
    /** A boolean. */
    public val Flag: MpvCodec<Boolean> = codec(MpvNode::Flag) { it.asBoolean() ?: mismatch("Boolean", it) }
    /** A whole number. */
    public val Int64: MpvCodec<Long> = codec(MpvNode::Int64) { it.asLong() ?: mismatch("Long", it) }
    /** A decimal number. */
    public val Dbl: MpvCodec<Double> = codec(MpvNode::Dbl) { it.asDouble() ?: mismatch("Double", it) }
    /** A text. */
    public val Str: MpvCodec<String> = codec(MpvNode::Str) { it.asString() ?: mismatch("String", it) }
    /** The node itself. */
    public val Node: MpvCodec<MpvNode> = codec({ it }) { it }

    /** One of [values], written as its [MpvChoice.mpvName]. */
    public fun <E> choice(values: List<E>): MpvCodec<E> where E : Enum<E>, E : MpvChoice = codec({ MpvNode.Str(it.mpvName) }) { node ->
        val text = node.asString()
        values.firstOrNull { it.mpvName == text } ?: mismatch("one of ${values.map { it.mpvName }}", node)
    }

    private fun <T> codec(enc: (T) -> MpvNode, dec: (MpvNode) -> T): MpvCodec<T> = object : MpvCodec<T> {
        override fun encode(value: T): MpvNode = enc(value)
        override fun decode(node: MpvNode): T = dec(node)
    }
}

/** Runs [decoder] and puts [name] in front of its message, so a format error says which property it was. */
internal fun <T> decodeNamed(name: String, decoder: MpvDecoder<T>, node: MpvNode): T = try {
    decoder.decode(node)
} catch (e: IllegalArgumentException) {
    throw IllegalArgumentException("$name: ${e.message}", e)
}
