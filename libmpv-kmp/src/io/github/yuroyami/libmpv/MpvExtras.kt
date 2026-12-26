package io.github.yuroyami.libmpv

/** [text] with mpv's property templates filled in, such as `${time-pos}`. */
public fun Mpv.expandText(text: String): MpvResult<String> = command(MpvCommands.expandText(text))

/** [path] with `~~/` and mpv's other path prefixes filled in. */
public fun Mpv.expandPath(path: String): MpvResult<String> = command(MpvCommands.expandPath(path))
