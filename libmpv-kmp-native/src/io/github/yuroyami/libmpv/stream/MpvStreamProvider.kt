package io.github.yuroyami.libmpv.stream

/**
 * Supplies the bytes of a URI to mpv. Registered for one protocol name; mpv then calls [open]
 * for every URI of that protocol, on one of its own threads.
 */
public interface MpvStreamProvider {
    /** A stream for [uri], or null when it cannot be opened, which mpv reports as a loading failure. */
    public fun open(uri: String): MpvStream?
}

/**
 * One open stream. [read], [seek], [size] and [close] run on mpv's demuxer thread, one at a time.
 * [cancel] runs on another thread, possibly while a [read] blocks. An exception from any of them is an
 * error for mpv, not a crash.
 */
// The JNI code resolves both interfaces by name, so the consumer rules keep them.
public interface MpvStream {
    /** Whether [seek] can work. mpv treats a non-seekable stream as live. */
    public val isSeekable: Boolean

    /**
     * Fills [into] with at most [MpvStreamBuffer.remaining] bytes. Returns the number of bytes written, 0 at the end of
     * the stream, a negative number on error. [into] is valid only during this call.
     */
    public fun read(into: MpvStreamBuffer): Int

    /** Moves to an absolute [offset]. Returns the new position, or a negative number when the seek failed. */
    public fun seek(offset: Long): Long

    /** The total size in bytes, or a negative number when unknown. */
    public fun size(): Long

    /** Releases the stream. The last call, apart from a late [cancel] that arrives before it returns. */
    public fun close()

    /** mpv asks a blocked [read] to return early. Called from another thread; must not block. Optional. */
    public fun cancel() {}
}

/** The memory that a [MpvStream.read] fills. On the JVM and Android it is `java.nio.ByteBuffer`. */
public expect abstract class MpvStreamBuffer {
    /** How many bytes still fit. */
    public fun remaining(): Int

    /** Copies [length] bytes of [source], from index [offset] on, and moves on by as many. */
    public open fun put(source: ByteArray, offset: Int, length: Int): MpvStreamBuffer
}
