package io.github.yuroyami.libmpv.view

import java.io.File
import java.nio.file.Files

internal actual fun writeTestFile(name: String, bytes: ByteArray): String =
    File(Files.createTempDirectory("libmpv-kmp-view-test").toFile(), name).apply { writeBytes(bytes); deleteOnExit() }.absolutePath
