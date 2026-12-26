package io.github.yuroyami.libmpv.stream

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.plus
import kotlinx.cinterop.usePinned
import platform.posix.memcpy

public actual abstract class MpvStreamBuffer internal constructor(private val start: CPointer<ByteVar>, private val size: Int) {
    private var position = 0

    /** The next free byte, for a stream that writes C memory itself. Write at most [remaining] bytes there. */
    public val address: CPointer<ByteVar> get() = (start + position)!!

    public actual fun remaining(): Int = size - position

    public actual open fun put(source: ByteArray, offset: Int, length: Int): MpvStreamBuffer {
        // Checked by hand: memcpy writes past the end of mpv's buffer without a word.
        if (offset < 0 || length < 0 || length > source.size - offset) throw IndexOutOfBoundsException("offset $offset, length $length, size ${source.size}")
        require(length <= remaining()) { "$length bytes do not fit into the ${remaining()} that remain" }
        if (length > 0) source.usePinned { memcpy(address, it.addressOf(offset), length.convert()) }
        position += length
        return this
    }
}

/** [size] bytes of mpv's own memory at [start]. */
internal class NativeStreamBuffer(start: CPointer<ByteVar>, size: Int) : MpvStreamBuffer(start, size)
