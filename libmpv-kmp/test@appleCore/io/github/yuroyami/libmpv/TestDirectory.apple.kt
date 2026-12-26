package io.github.yuroyami.libmpv

import platform.Foundation.NSTemporaryDirectory

internal actual fun testDirectory(): String = NSTemporaryDirectory()
