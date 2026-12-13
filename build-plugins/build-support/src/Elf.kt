package io.github.yuroyami.libmpv.buildtools

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the parts of an ELF file the native checks need. Little-endian only, which every Android ABI is. */
object Elf {
    private const val PT_LOAD = 1L
    private const val PT_NOTE = 4L
    private const val NT_ANDROID_TYPE_IDENT = 1
    private const val SHT_DYNSYM = 11L
    private const val SHN_UNDEF = 0
    private const val STB_GLOBAL = 1
    private const val STB_WEAK = 2

    /** Every PT_LOAD program header's p_align, in file order. Throws [IllegalArgumentException] on a non-ELF file. */
    fun loadAlignments(bytes: ByteArray): List<Long> =
        programHeaders(bytes).filter { it.type == PT_LOAD }.map { it.align }

    /**
     * The API level in the NDK's `Android` note, which is the level the library was linked for.
     * Null when the file has no such note.
     */
    fun androidApiLevel(bytes: ByteArray): Int? {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (ph in programHeaders(bytes).filter { it.type == PT_NOTE }) {
            val end = minOf(ph.offset + ph.fileSize, bytes.size.toLong())
            var pos = ph.offset
            while (pos + 12 <= end) {
                val nameSize = buf.getInt(pos.toInt())
                val descSize = buf.getInt(pos.toInt() + 4)
                val type = buf.getInt(pos.toInt() + 8)
                val descStart = pos + 12 + padded(nameSize)
                if (nameSize < 0 || descSize < 0 || descStart + descSize > end) break
                val name = String(bytes, (pos + 12).toInt(), maxOf(nameSize - 1, 0), Charsets.ISO_8859_1)
                if (name == "Android" && type == NT_ANDROID_TYPE_IDENT && descSize >= 4) return buf.getInt(descStart.toInt())
                pos = descStart + padded(descSize)
            }
        }
        return null
    }

    /** `e_machine`: 183 for AArch64, 40 for ARM, 62 for x86-64, 3 for x86. */
    fun machine(bytes: ByteArray): Int {
        tableLayout(bytes)
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getShort(0x12).toInt() and 0xffff
    }

    /** True for an ELFCLASS64 file. */
    fun is64(bytes: ByteArray): Boolean = tableLayout(bytes).is64

    /**
     * The names that the dynamic symbol table defines with global or weak binding: what a
     * `System.loadLibrary` caller can find. [bytes] is the whole file, since `.dynsym` sits behind the code.
     */
    fun exportedSymbols(bytes: ByteArray): Set<String> {
        val is64 = tableLayout(bytes).is64
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun u32(at: Long): Long = buf.getInt(at.toInt()).toLong() and 0xffffffffL
        fun u16(at: Long): Int = buf.getShort(at.toInt()).toInt() and 0xffff
        fun word(at: Long): Long = if (is64) buf.getLong(at.toInt()) else u32(at)
        val shoff = word(if (is64) 0x28 else 0x20)
        val shentsize = u16(if (is64) 0x3aL else 0x2eL)
        val shnum = u16(if (is64) 0x3cL else 0x30L)
        require(shoff + shentsize.toLong() * shnum <= bytes.size) { "section headers past the end of the file" }

        class Section(val type: Long, val offset: Long, val size: Long, val link: Int, val entrySize: Long)
        val sections = (0 until shnum).map { i ->
            val base = shoff + i.toLong() * shentsize
            if (is64) {
                Section(u32(base + 4), word(base + 0x18), word(base + 0x20), u32(base + 0x28).toInt(), word(base + 0x38))
            } else {
                Section(u32(base + 4), u32(base + 0x10), u32(base + 0x14), u32(base + 0x18).toInt(), u32(base + 0x24))
            }
        }
        val names = mutableSetOf<String>()
        for (table in sections.filter { it.type == SHT_DYNSYM && it.entrySize > 0 }) {
            val strings = sections.getOrNull(table.link) ?: continue
            require(table.offset + table.size <= bytes.size && strings.offset + strings.size <= bytes.size) {
                "symbol table past the end of the file"
            }
            for (i in 0 until table.size / table.entrySize) {
                val base = table.offset + i * table.entrySize
                val info = bytes[(base + if (is64) 4 else 12).toInt()].toInt() and 0xff
                val shndx = u16(base + if (is64) 6 else 14)
                val binding = info shr 4
                if (shndx == SHN_UNDEF || (binding != STB_GLOBAL && binding != STB_WEAK)) continue
                val nameAt = strings.offset + u32(base)
                var end = nameAt
                while (end < strings.offset + strings.size && bytes[end.toInt()] != 0.toByte()) end++
                names += String(bytes, nameAt.toInt(), (end - nameAt).toInt(), Charsets.ISO_8859_1)
            }
        }
        return names
    }

    /**
     * The start of [file] through its program headers and notes: all that [loadAlignments] and
     * [androidApiLevel] look at, without reading the megabytes of library behind them.
     */
    fun headerBytes(file: File): ByteArray = RandomAccessFile(file, "r").use { raf ->
        fun prefix(length: Long): ByteArray {
            val bytes = ByteArray(minOf(length, raf.length()).toInt())
            raf.seek(0)
            raf.readFully(bytes)
            return bytes
        }
        val table = prefix(tableLayout(prefix(0x40)).end)
        val notesEnd = programHeaders(table).filter { it.type == PT_NOTE }.maxOfOrNull { it.offset + it.fileSize } ?: 0L
        if (notesEnd > table.size) prefix(notesEnd) else table
    }

    private fun padded(size: Int): Long = ((size + 3) and 3.inv()).toLong()

    private class ProgramHeader(val type: Long, val offset: Long, val fileSize: Long, val align: Long)

    /** Where the program header table sits, read from the ELF header. */
    private class TableLayout(val is64: Boolean, val offset: Long, val entrySize: Int, val count: Int) {
        val end: Long get() = offset + entrySize.toLong() * count
    }

    private fun tableLayout(bytes: ByteArray): TableLayout {
        require(
            bytes.size >= 0x40 && bytes[0] == 0x7f.toByte() && bytes[1] == 'E'.code.toByte() &&
                bytes[2] == 'L'.code.toByte() && bytes[3] == 'F'.code.toByte(),
        ) { "not an ELF file" }
        val is64 = bytes[4] == 2.toByte()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val phoff = if (is64) buf.getLong(0x20) else buf.getInt(0x1c).toLong() and 0xffffffffL
        val phentsize = buf.getShort(if (is64) 0x36 else 0x2a).toInt() and 0xffff
        val phnum = buf.getShort(if (is64) 0x38 else 0x2c).toInt() and 0xffff
        return TableLayout(is64, phoff, phentsize, phnum)
    }

    private fun programHeaders(bytes: ByteArray): List<ProgramHeader> {
        val layout = tableLayout(bytes)
        val is64 = layout.is64
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun u32(at: Int): Long = buf.getInt(at).toLong() and 0xffffffffL
        val phoff = layout.offset
        val phentsize = layout.entrySize
        val phnum = layout.count
        return (0 until phnum).map { i ->
            val base = (phoff + i.toLong() * phentsize).toInt()
            if (is64) {
                ProgramHeader(u32(base), buf.getLong(base + 0x08), buf.getLong(base + 0x20), buf.getLong(base + 0x30))
            } else {
                ProgramHeader(u32(base), u32(base + 0x04), u32(base + 0x10), u32(base + 0x1c))
            }
        }
    }
}
