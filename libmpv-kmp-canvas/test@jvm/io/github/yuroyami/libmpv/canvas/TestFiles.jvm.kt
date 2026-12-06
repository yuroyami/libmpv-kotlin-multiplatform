package io.github.yuroyami.libmpv.canvas

import java.io.File
import java.nio.file.Files

internal actual fun writeTestFile(name: String, bytes: ByteArray): String =
    File(Files.createTempDirectory("libmpv-kmp-canvas-test").toFile(), name).apply { writeBytes(bytes); deleteOnExit() }.absolutePath
