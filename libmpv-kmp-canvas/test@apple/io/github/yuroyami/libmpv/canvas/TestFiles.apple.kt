package io.github.yuroyami.libmpv.canvas

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSTemporaryDirectory
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.getpid

@OptIn(ExperimentalForeignApi::class)
internal actual fun writeTestFile(name: String, bytes: ByteArray): String {
    val path = "${NSTemporaryDirectory()}libmpv-kmp-canvas-${getpid()}-$name"
    val file = fopen(path, "wb") ?: error("cannot write $path")
    try {
        if (bytes.isNotEmpty()) bytes.usePinned { check(fwrite(it.addressOf(0), 1u, bytes.size.toULong(), file) == bytes.size.toULong()) }
    } finally {
        fclose(file)
    }
    return path
}
