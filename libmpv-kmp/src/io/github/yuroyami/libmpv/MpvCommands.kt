package io.github.yuroyami.libmpv

/**
 * Every mpv command this library names, as a function whose arguments are the ones the mpv manual
 * lists, in order. An optional argument that is null is left out: at the end it is dropped, and in
 * the middle the command switches to mpv's named arguments, so no later argument moves into its
 * slot. Each command also carries the type of its result, Unit when mpv answers nothing.
 * MpvCatalogTest checks each name and each argument against mpv's own command-list.
 */
public object MpvCommands {

    // Files and playback

    /**
     * `loadfile`: plays [target], a path or a URL. [options] are per-file option overrides. Answers the id of the
     * playlist entry, the one [MpvEvent.StartFile] and [MpvEvent.EndFile] carry.
     */
    public fun loadFile(
        target: String,
        mode: LoadFileMode = LoadFileMode.Replace,
        index: Int? = null,
        options: Map<String, String> = emptyMap(),
    ): MpvTypedCommand<Long> = MpvCommand.buildNamed(
        "loadfile",
        "url" to target,
        "flags" to mode.mpvName,
        "index" to index,
        "options" to options.takeIf { it.isNotEmpty() }?.let { MpvNode.Dict(it.mapValues { (_, v) -> MpvNode.Str(v) }) },
    ).returning(resultField("playlist_entry_id", MpvCodecs.Int64))

    /** `loadlist`: loads a playlist file. */
    public fun loadList(path: String, mode: LoadListMode = LoadListMode.Replace, index: Int? = null): MpvTypedCommand<MpvLoadedList> =
        MpvCommand.build("loadlist", path, mode.mpvName, index).returning(MpvLoadedList.Codec)

    /** `seek`: moves by or to [seconds], depending on [mode]. */
    public fun seek(
        seconds: Double,
        mode: SeekMode = SeekMode.Relative,
        precision: SeekPrecision = SeekPrecision.Default,
    ): MpvTypedCommand<Unit> = MpvCommand.build(
        "seek",
        seconds,
        listOf(mode.mpvName, precision.mpvName).filter { it.isNotEmpty() }.joinToString("+"),
    )

    /** `revert-seek`: undoes the last seek, or marks the current position. */
    public fun revertSeek(mode: RevertSeekMode? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("revert-seek", mode?.mpvName)

    /** `frame-step`: steps [frames] forward. */
    public fun frameStep(frames: Int = 1, mode: FrameStepMode = FrameStepMode.Play): MpvTypedCommand<Unit> =
        MpvCommand.build("frame-step", frames, mode.mpvName)

    /** `frame-back-step`: steps one frame back, which needs a seekable file. */
    public fun frameBackStep(): MpvTypedCommand<Unit> = MpvCommand.build("frame-back-step")

    /** `stop`: stops playback. [keepPlaylist] leaves the playlist loaded. */
    public fun stop(keepPlaylist: Boolean = false): MpvTypedCommand<Unit> =
        MpvCommand.build("stop", if (keepPlaylist) "keep-playlist" else null)

    /** `quit`: ends the core with an optional exit code. */
    public fun quit(code: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("quit", code)

    /** `quit-watch-later`: quits and writes the resume file. */
    public fun quitWatchLater(code: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("quit-watch-later", code)

    // Properties

    /**
     * `set`: writes a property by name. mpv takes the value as a string, so a flag or a number is
     * sent in its string form; for a list or a map, use `Mpv.setNode`.
     */
    public fun set(name: String, value: MpvNode): MpvTypedCommand<Unit> = MpvCommand.build("set", name, value.commandString())

    /** `set`: writes a property from the catalog, from its own type. */
    public fun <T> set(property: MpvWritable<T>, value: T): MpvTypedCommand<Unit> = set(property.name, property.encode(value))

    /** `del`: removes a property that can be unset. */
    public fun del(name: String): MpvTypedCommand<Unit> = MpvCommand.build("del", name)

    /** `add`: adds [value] to a numeric property. */
    public fun add(name: String, value: Double = 1.0): MpvTypedCommand<Unit> = MpvCommand.build("add", name, value)

    /** `cycle`: steps a property through its values. */
    public fun cycle(name: String, direction: CycleDirection = CycleDirection.Up): MpvTypedCommand<Unit> =
        MpvCommand.build("cycle", name, direction.mpvName)

    /** `multiply`: multiplies a numeric property. */
    public fun multiply(name: String, factor: Double): MpvTypedCommand<Unit> = MpvCommand.build("multiply", name, factor)

    /** `cycle-values`: steps a property through the values given here, sent as strings like [set]. */
    public fun cycleValues(name: String, values: List<MpvNode>, reverse: Boolean = false): MpvTypedCommand<Unit> =
        MpvCommand(
            buildList {
                add(MpvNode.Str("cycle-values"))
                if (reverse) add(MpvNode.Str("!reverse"))
                add(MpvNode.Str(name))
                values.forEach { add(MpvNode.Str(it.commandString())) }
            },
        ).returning(NoResult)

    /** A flag or a number as mpv's command parser reads it. */
    private fun MpvNode.commandString(): String =
        asString() ?: throw IllegalArgumentException("set and cycle-values take a string, a flag or a number, not $this")

    // Screenshots

    /**
     * `screenshot`: writes a screenshot to the screenshot directory and answers its path. [eachFrame] writes one for
     * every frame until the next call with [eachFrame], and that call answers null.
     */
    public fun screenshot(mode: ScreenshotMode = ScreenshotMode.Subtitles, eachFrame: Boolean = false): MpvTypedCommand<String?> =
        MpvCommand.build("screenshot", mode.mpvName + if (eachFrame) "+each-frame" else "").returning(ScreenshotFile)

    /** `screenshot-to-file`: writes a screenshot to [path]. */
    public fun screenshotToFile(path: String, mode: ScreenshotMode = ScreenshotMode.Subtitles): MpvTypedCommand<Unit> =
        MpvCommand.build("screenshot-to-file", path, mode.mpvName)

    /** `screenshot-raw`: answers the frame as pixels in memory. */
    public fun screenshotRaw(
        mode: ScreenshotMode = ScreenshotMode.Subtitles,
        format: ScreenshotRawFormat = ScreenshotRawFormat.Bgr0,
    ): MpvTypedCommand<MpvRawImage> = MpvCommand.build("screenshot-raw", mode.mpvName, format.mpvName).returning(MpvRawImage.Codec)

    // The playlist

    /** Plays the next playlist entry. [mode] says what happens after the last one. */
    public fun playlistNext(mode: PlaylistNextMode = PlaylistNextMode.Weak): MpvTypedCommand<Unit> =
        MpvCommand.build("playlist-next", mode.mpvName)

    /** Plays the previous playlist entry. [mode] says what happens before the first one. */
    public fun playlistPrev(mode: PlaylistNextMode = PlaylistNextMode.Weak): MpvTypedCommand<Unit> =
        MpvCommand.build("playlist-prev", mode.mpvName)

    /** Plays the next entry that came from another playlist file. */
    public fun playlistNextPlaylist(): MpvTypedCommand<Unit> = MpvCommand.build("playlist-next-playlist")

    /** Plays the first of the earlier entries that came from another playlist file. */
    public fun playlistPrevPlaylist(): MpvTypedCommand<Unit> = MpvCommand.build("playlist-prev-playlist")

    /** `playlist-play-index`: plays one entry, by index or by one of mpv's two words. [preserveOptions] keeps the options of the current file. */
    public fun playlistPlayIndex(index: PlaylistIndex, preserveOptions: Boolean? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("playlist-play-index", PlaylistIndex.Codec.encode(index), preserveOptions)

    /** Removes every playlist entry but the one that plays. */
    public fun playlistClear(): MpvTypedCommand<Unit> = MpvCommand.build("playlist-clear")

    /** `playlist-remove`: removes one entry, by index or [PlaylistIndex.Current]. */
    public fun playlistRemove(index: PlaylistIndex): MpvTypedCommand<Unit> {
        require(index != PlaylistIndex.None) { "playlist-remove takes an index or current, not none" }
        return MpvCommand.build("playlist-remove", PlaylistIndex.Codec.encode(index))
    }

    /** Moves the entry at [from] so it takes the place of the entry at [to]. */
    public fun playlistMove(from: Int, to: Int): MpvTypedCommand<Unit> = MpvCommand.build("playlist-move", from, to)

    /** Shuffles the playlist. */
    public fun playlistShuffle(): MpvTypedCommand<Unit> = MpvCommand.build("playlist-shuffle")

    /** Undoes the last [playlistShuffle], as far as possible. */
    public fun playlistUnshuffle(): MpvTypedCommand<Unit> = MpvCommand.build("playlist-unshuffle")

    // External tracks

    /** `sub-add`: loads a subtitle file or URL. */
    public fun subAdd(
        url: String,
        mode: SubAddMode = SubAddMode.Select,
        title: String? = null,
        lang: String? = null,
    ): MpvTypedCommand<Unit> = MpvCommand.buildNamed("sub-add", "url" to url, "flags" to mode.mpvName, "title" to title, "lang" to lang)

    /** Removes a subtitle track that came from its own file: [id], or the current one. */
    public fun subRemove(id: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("sub-remove", id)

    /** Loads a subtitle track from its file again: [id], or the current one. */
    public fun subReload(id: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("sub-reload", id)

    /** `sub-step`: shifts subtitle timing by [skip] subtitles. */
    public fun subStep(skip: Int, which: SubtitleSlot = SubtitleSlot.Primary): MpvTypedCommand<Unit> =
        MpvCommand.build("sub-step", skip, which.mpvName)

    /** `sub-seek`: seeks the video to the next or previous subtitle. */
    public fun subSeek(skip: Int, which: SubtitleSlot = SubtitleSlot.Primary): MpvTypedCommand<Unit> =
        MpvCommand.build("sub-seek", skip, which.mpvName)

    /** Loads an audio file and adds its track. */
    public fun audioAdd(
        url: String,
        mode: SubAddMode = SubAddMode.Select,
        title: String? = null,
        lang: String? = null,
    ): MpvTypedCommand<Unit> = MpvCommand.buildNamed("audio-add", "url" to url, "flags" to mode.mpvName, "title" to title, "lang" to lang)

    /** Removes an audio track that came from its own file: [id], or the current one. */
    public fun audioRemove(id: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("audio-remove", id)

    /** Loads an audio track from its file again: [id], or the current one. */
    public fun audioReload(id: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("audio-reload", id)

    /** `video-add`: loads a video file or URL as a track. [albumArt] marks it as the still picture of the audio. */
    public fun videoAdd(
        url: String,
        mode: SubAddMode = SubAddMode.Select,
        title: String? = null,
        lang: String? = null,
        albumArt: Boolean? = null,
    ): MpvTypedCommand<Unit> =
        MpvCommand.buildNamed("video-add", "url" to url, "flags" to mode.mpvName, "title" to title, "lang" to lang, "albumart" to albumArt)

    /** Removes a video track that came from its own file: [id], or the current one. */
    public fun videoRemove(id: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("video-remove", id)

    /** Loads a video track from its file again: [id], or the current one. */
    public fun videoReload(id: Int? = null): MpvTypedCommand<Unit> = MpvCommand.build("video-reload", id)

    /** `rescan-external-files`: looks again for files beside the one playing. */
    public fun rescanExternalFiles(mode: RescanMode = RescanMode.Reselect): MpvTypedCommand<Unit> =
        MpvCommand.build("rescan-external-files", mode.mpvName)

    // On-screen text

    /** `show-text`: shows [text] on the OSD for [durationMs]. */
    public fun showText(text: String, durationMs: Int? = null, level: Int? = null): MpvTypedCommand<Unit> =
        MpvCommand.buildNamed("show-text", "text" to text, "duration" to durationMs, "level" to level)

    /** Shows the progress on the on-screen display. */
    public fun showProgress(): MpvTypedCommand<Unit> = MpvCommand.build("show-progress")

    /** `expand-text`: expands mpv's property templates, such as `${time-pos}`. */
    public fun expandText(text: String): MpvTypedCommand<String> = MpvCommand.build("expand-text", text).returning(MpvCodecs.Str)

    /** `expand-path`: expands `~~/` and the other mpv path prefixes. */
    public fun expandPath(path: String): MpvTypedCommand<String> = MpvCommand.build("expand-path", path).returning(MpvCodecs.Str)

    /** `print-text`: writes to mpv's log at info level. */
    public fun printText(text: String): MpvTypedCommand<Unit> = MpvCommand.build("print-text", text)

    /** `escape-ass`: escapes text so libass draws it literally. */
    public fun escapeAss(text: String): MpvTypedCommand<String> = MpvCommand.build("escape-ass", text).returning(MpvCodecs.Str)

    /**
     * `osd-overlay`: draws ASS over the video. mpv takes this command with named arguments only. Answers the box around
     * the text when [computeBounds] is on, else null.
     */
    public fun osdOverlay(
        id: Int,
        format: OsdOverlayFormat,
        data: String,
        resX: Int = 0,
        resY: Int = 720,
        z: Int = 0,
        hidden: Boolean = false,
        computeBounds: Boolean = false,
    ): MpvTypedCommand<MpvOverlayBounds?> = MpvCommand.named(
        "osd-overlay",
        "id" to id,
        "format" to format.mpvName,
        "data" to data,
        "res_x" to resX,
        "res_y" to resY,
        "z" to z,
        "hidden" to hidden,
        "compute_bounds" to computeBounds,
    ).returning(MpvOverlayBounds.Codec)

    // Configuration, filters and scripts

    /** Saves the position and the settings of the current file, so it can resume later. */
    public fun writeWatchLaterConfig(): MpvTypedCommand<Unit> = MpvCommand.build("write-watch-later-config")

    /** Deletes the saved position of [filename], or of the current file. */
    public fun deleteWatchLaterConfig(filename: String? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("delete-watch-later-config", filename)

    /** `keypress`: sends a key as if the user pressed it. */
    public fun keypress(name: String, scale: Double? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("keypress", name, scale)

    /** Presses the key [name] and holds it. */
    public fun keydown(name: String): MpvTypedCommand<Unit> = MpvCommand.build("keydown", name)

    /** Releases the key [name], or every key. */
    public fun keyup(name: String? = null): MpvTypedCommand<Unit> = MpvCommand.build("keyup", name)

    /** `keybind`: binds a key to an input command. mpv shows [comment] in its list of key bindings. */
    public fun keybind(name: String, command: String, comment: String? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("keybind", name, command, comment)

    /** `af`: changes the audio filter chain. */
    public fun af(operation: FilterOperation, value: String): MpvTypedCommand<Unit> =
        MpvCommand.build("af", operation.mpvName, value)

    /** `vf`: changes the video filter chain. */
    public fun vf(operation: FilterOperation, value: String): MpvTypedCommand<Unit> =
        MpvCommand.build("vf", operation.mpvName, value)

    /** Sends [command] with [argument] to the audio filter with the label [label]. */
    public fun afCommand(label: String, command: String, argument: String, target: String? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("af-command", label, command, argument, target)

    /** Sends [command] with [argument] to the video filter with the label [label]. */
    public fun vfCommand(label: String, command: String, argument: String, target: String? = null): MpvTypedCommand<Unit> =
        MpvCommand.build("vf-command", label, command, argument, target)

    /** Sends a message to every script and client. */
    public fun scriptMessage(vararg args: String): MpvTypedCommand<Unit> =
        MpvCommand.build("script-message", *args)

    /** Sends a message to the client named [target]. */
    public fun scriptMessageTo(target: String, vararg args: String): MpvTypedCommand<Unit> =
        MpvCommand.build("script-message-to", target, *args)

    /** `script-binding`: runs the key binding [name] of a script. The script gets [arg] with the event. */
    public fun scriptBinding(name: String, arg: String? = null): MpvTypedCommand<Unit> = MpvCommand.build("script-binding", name, arg)

    /** `ab-loop`: sets the next A-B loop point, or clears both. */
    public fun abLoop(): MpvTypedCommand<Unit> = MpvCommand.build("ab-loop")

    /** `drop-buffers`: throws away decoded and demuxed data, for a hard resync. */
    public fun dropBuffers(): MpvTypedCommand<Unit> = MpvCommand.build("drop-buffers")

    /** Applies the options of the profile [name], or restores the ones from before. */
    public fun applyProfile(name: String, mode: ApplyProfileMode = ApplyProfileMode.Apply): MpvTypedCommand<Unit> =
        MpvCommand.build("apply-profile", name, mode.mpvName)

    /** `load-script`: starts a script and answers the client id it runs under. */
    public fun loadScript(path: String): MpvTypedCommand<Long> =
        MpvCommand.build("load-script", path).returning(resultField("client_id", MpvCodecs.Int64))

    /** Reads the options of the configuration file at [path]. */
    public fun loadConfigFile(path: String): MpvTypedCommand<Unit> = MpvCommand.build("load-config-file", path)

    /** Adds the key bindings of the file at [path]. */
    public fun loadInputConf(path: String): MpvTypedCommand<Unit> = MpvCommand.build("load-input-conf", path)

    /** `change-list`: adds to, removes from or clears a list option. */
    public fun changeList(name: String, operation: ChangeListOp, value: String): MpvTypedCommand<Unit> =
        MpvCommand.build("change-list", name, operation.mpvName, value)

    /** `dump-cache`: writes the cached range between [start] and [end] to a file. A null bound leaves that side open, mpv's `no`. */
    public fun dumpCache(start: Double?, end: Double?, filename: String): MpvTypedCommand<Unit> =
        MpvCommand.build("dump-cache", start ?: "no", end ?: "no", filename)

    /** Writes the part between the A-B loop points from the cache to [filename]. */
    public fun abLoopDumpCache(filename: String): MpvTypedCommand<Unit> = MpvCommand.build("ab-loop-dump-cache", filename)

    /** Moves the A-B loop points to the times where [abLoopDumpCache] would cut. */
    public fun abLoopAlignCache(): MpvTypedCommand<Unit> = MpvCommand.build("ab-loop-align-cache")

    /** `ignore`: does nothing, which is what an input binding uses to swallow a key. */
    public fun ignore(): MpvTypedCommand<Unit> = MpvCommand.build("ignore")

    /**
     * Every command above with a sample call, so a test can compare the names against mpv's own
     * `command-list`. The arguments are only there to build a command; nothing runs them.
     */
    internal val all: List<Pair<String, () -> MpvCommand>> = listOf(
        "loadfile" to { loadFile("a.mkv") },
        "loadlist" to { loadList("a.m3u") },
        "seek" to { seek(10.0) },
        "revert-seek" to { revertSeek() },
        "frame-step" to { frameStep() },
        "frame-back-step" to { frameBackStep() },
        "stop" to { stop() },
        "quit" to { quit() },
        "quit-watch-later" to { quitWatchLater() },
        "set" to { set("pause", MpvNode.Flag(true)) },
        "del" to { del("user-data/x") },
        "add" to { add("volume") },
        "cycle" to { cycle("pause") },
        "multiply" to { multiply("speed", 2.0) },
        "cycle-values" to { cycleValues("speed", listOf(MpvNode.Dbl(1.0), MpvNode.Dbl(2.0))) },
        "screenshot" to { screenshot() },
        "screenshot-to-file" to { screenshotToFile("/tmp/a.png") },
        "screenshot-raw" to { screenshotRaw() },
        "playlist-next" to { playlistNext() },
        "playlist-prev" to { playlistPrev() },
        "playlist-next-playlist" to { playlistNextPlaylist() },
        "playlist-prev-playlist" to { playlistPrevPlaylist() },
        "playlist-play-index" to { playlistPlayIndex(PlaylistIndex.Current) },
        "playlist-clear" to { playlistClear() },
        "playlist-remove" to { playlistRemove(PlaylistIndex.Current) },
        "playlist-move" to { playlistMove(0, 1) },
        "playlist-shuffle" to { playlistShuffle() },
        "playlist-unshuffle" to { playlistUnshuffle() },
        "sub-add" to { subAdd("a.srt") },
        "sub-remove" to { subRemove() },
        "sub-reload" to { subReload() },
        "sub-step" to { subStep(1) },
        "sub-seek" to { subSeek(1) },
        "audio-add" to { audioAdd("a.mka") },
        "audio-remove" to { audioRemove() },
        "audio-reload" to { audioReload() },
        "video-add" to { videoAdd("a.mkv") },
        "video-remove" to { videoRemove() },
        "video-reload" to { videoReload() },
        "rescan-external-files" to { rescanExternalFiles() },
        "show-text" to { showText("hello") },
        "show-progress" to { showProgress() },
        "expand-text" to { expandText("x") },
        "expand-path" to { expandPath("~~/") },
        "print-text" to { printText("x") },
        "escape-ass" to { escapeAss("x") },
        "osd-overlay" to { osdOverlay(1, OsdOverlayFormat.AssEvents, "") },
        "write-watch-later-config" to { writeWatchLaterConfig() },
        "delete-watch-later-config" to { deleteWatchLaterConfig() },
        "keypress" to { keypress("a") },
        "keydown" to { keydown("a") },
        "keyup" to { keyup() },
        "keybind" to { keybind("a", "ignore") },
        "af" to { af(FilterOperation.Set, "") },
        "vf" to { vf(FilterOperation.Set, "") },
        "af-command" to { afCommand("l", "c", "a") },
        "vf-command" to { vfCommand("l", "c", "a") },
        "script-message" to { scriptMessage("x") },
        "script-message-to" to { scriptMessageTo("t", "x") },
        "script-binding" to { scriptBinding("x") },
        "ab-loop" to { abLoop() },
        "drop-buffers" to { dropBuffers() },
        "apply-profile" to { applyProfile("fast") },
        "load-script" to { loadScript("a.lua") },
        "load-config-file" to { loadConfigFile("mpv.conf") },
        "load-input-conf" to { loadInputConf("input.conf") },
        "change-list" to { changeList("sub-file-paths", ChangeListOp.Append, "x") },
        "dump-cache" to { dumpCache(0.0, 1.0, "/tmp/a.mkv") },
        "ab-loop-dump-cache" to { abLoopDumpCache("/tmp/a.mkv") },
        "ab-loop-align-cache" to { abLoopAlignCache() },
        "ignore" to { ignore() },
    )
}
