package io.github.yuroyami.libmpv

public fun Mpv.expandText(text: String): MpvResult<String> = command(MpvCommands.expandText(text)).map { it.asString().orEmpty() }
public fun Mpv.expandPath(path: String): MpvResult<String> = command(MpvCommands.expandPath(path)).map { it.asString().orEmpty() }
