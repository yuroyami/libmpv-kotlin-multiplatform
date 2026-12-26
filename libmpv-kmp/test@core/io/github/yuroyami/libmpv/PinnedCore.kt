package io.github.yuroyami.libmpv

/** A started core without audio or video output when it is the pinned mpv, or null after it printed why the test skips. */
internal fun startPinnedCore(): Mpv? {
    val mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }
    val found = mpv.getString("mpv-version").orEmpty()
    if (BuildInfo.MPV in found) return mpv
    mpv.close()
    println("skipped: $found is not the pinned mpv ${BuildInfo.MPV}")
    return null
}
