package io.github.yuroyami.libmpv

/**
 * The values libmpv passes and returns: the `mpv_node` tree, as Kotlin data.
 *
 * Readers such as [asLong] answer null on a shape mismatch, with the leniency mpv itself has:
 * an [Int64] reads as a double, a [Dbl] with no fraction reads as a long, a [Flag] reads from an
 * integer 0 or 1 and from the strings `yes` and `no`.
 */
public sealed interface MpvNode {
    /** No value. */
    public data object None : MpvNode
    /**
     * A text.
     *
     * @property value The text.
     */
    public data class Str(val value: String) : MpvNode
    /**
     * A boolean.
     *
     * @property value The boolean.
     */
    public data class Flag(val value: Boolean) : MpvNode
    /**
     * A whole number.
     *
     * @property value The number.
     */
    public data class Int64(val value: Long) : MpvNode
    /**
     * A decimal number.
     *
     * @property value The number.
     */
    public data class Dbl(val value: Double) : MpvNode
    /**
     * A list of nodes.
     *
     * @property values The nodes, in order.
     */
    public data class Arr(val values: List<MpvNode>) : MpvNode
    /**
     * A map from names to nodes.
     *
     * @property values The nodes by name.
     */
    public data class Dict(val values: Map<String, MpvNode>) : MpvNode

    /**
     * A byte array, compared by content.
     *
     * @property value The bytes. They are not copied.
     */
    public class Bytes(public val value: ByteArray) : MpvNode {
    /** True for [Bytes] with the same content. */
        override fun equals(other: Any?): Boolean = other is Bytes && value.contentEquals(other.value)
    /** A hash of the content. */
        override fun hashCode(): Int = value.contentHashCode()
    /** The size, not the content. */
        override fun toString(): String = "Bytes(${value.size} bytes)"
    }

    /** Builds nodes from Kotlin values. */
    public companion object {
        /** A node from a Kotlin value: null, String, Boolean, Int, Long, Float, Double, ByteArray, List, Map with String keys. */
        public fun of(value: Any?): MpvNode = when (value) {
            null -> None
            is MpvNode -> value
            is String -> Str(value)
            is Boolean -> Flag(value)
            is Int -> Int64(value.toLong())
            is Long -> Int64(value)
            is Float -> Dbl(value.toDouble())
            is Double -> Dbl(value)
            is ByteArray -> Bytes(value)
            is List<*> -> Arr(value.map(::of))
            is Map<*, *> -> Dict(value.entries.associate { (k, v) -> k.toString() to of(v) })
            else -> throw IllegalArgumentException("no mpv node for ${value::class.simpleName}")
        }
    }
}

/** The value as text, or null for no value, a list, a map or bytes. A boolean reads as `yes` or `no`. */
public fun MpvNode.asString(): String? = when (this) {
    is MpvNode.Str -> value
    is MpvNode.Int64 -> value.toString()
    is MpvNode.Dbl -> value.toString()
    is MpvNode.Flag -> if (value) "yes" else "no"
    else -> null
}

/** The value as a whole number, or null when it is not one. True reads as 1. */
public fun MpvNode.asLong(): Long? = when (this) {
    is MpvNode.Int64 -> value
    is MpvNode.Dbl -> if (value % 1.0 == 0.0) value.toLong() else null
    is MpvNode.Flag -> if (value) 1L else 0L
    else -> null
}

/** The number, or null when the node is something else. */
public fun MpvNode.asDouble(): Double? = when (this) {
    is MpvNode.Dbl -> value
    is MpvNode.Int64 -> value.toDouble()
    else -> null
}

/** The value as a boolean, also from 0, 1, `yes`, `no`, `true` and `false`, or null. */
public fun MpvNode.asBoolean(): Boolean? = when (this) {
    is MpvNode.Flag -> value
    is MpvNode.Int64 -> when (value) {
        0L -> false
        1L -> true
        else -> null
    }
    is MpvNode.Str -> when (value) {
        "yes", "true" -> true
        "no", "false" -> false
        else -> null
    }
    else -> null
}

/** The list, or null when the node is something else. */
public fun MpvNode.asList(): List<MpvNode>? = (this as? MpvNode.Arr)?.values

/** The map, or null when the node is something else. */
public fun MpvNode.asMap(): Map<String, MpvNode>? = (this as? MpvNode.Dict)?.values

/** The bytes, or null when the node is something else. */
public fun MpvNode.asBytes(): ByteArray? = (this as? MpvNode.Bytes)?.value
