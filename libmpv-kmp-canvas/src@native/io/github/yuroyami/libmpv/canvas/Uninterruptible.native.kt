package io.github.yuroyami.libmpv.canvas

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

/** A native thread has no interrupt. */
internal actual fun <T> runBlockingUninterruptibly(block: suspend CoroutineScope.() -> T): T = runBlocking(block = block)
