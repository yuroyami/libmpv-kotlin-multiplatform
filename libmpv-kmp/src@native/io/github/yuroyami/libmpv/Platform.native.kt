package io.github.yuroyami.libmpv

import kotlin.native.concurrent.ThreadLocal
import kotlinx.atomicfu.atomic

private val nextThreadKey = atomic(1L)

/** Taken from [nextThreadKey] the first time a thread asks: Kotlin/Native has no common thread id. */
@ThreadLocal
private object ThreadKey {
    val value: Long = nextThreadKey.getAndIncrement()
}

internal actual fun currentThreadKey(): Long = ThreadKey.value

internal actual fun logError(message: String, error: Throwable) {
    println("libmpv-kmp: $message")
    println(error.stackTraceToString())
}

internal actual fun requirePlatformReady() {}

/** The file of the certificate authorities that a core trusts. Null when there is none, and then every certificate check fails. */
internal expect val caFile: String?

internal actual fun applyPlatformDefaults(mpv: Mpv) {
    // mpv has no window of its own here. The null output always opens, so a file that starts before its surface keeps its video.
    mpv.setOption("vo", "null")
    mpv.setOption("tls-verify", "yes")
    caFile?.let { mpv.setOption("tls-ca-file", it) }
}
