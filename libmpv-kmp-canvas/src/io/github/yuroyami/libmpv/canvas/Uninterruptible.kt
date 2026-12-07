package io.github.yuroyami.libmpv.canvas

import kotlinx.coroutines.CoroutineScope

/**
 * [kotlinx.coroutines.runBlocking] that an interrupt of the thread cannot end, for the waits of a close. When
 * [block] has returned, the thread's interrupt flag is set again if an interrupt came. [block] must only wait,
 * because an interrupt runs it again.
 */
internal expect fun <T> runBlockingUninterruptibly(block: suspend CoroutineScope.() -> T): T
