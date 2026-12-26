package io.github.yuroyami.libmpv

/** Everything mpv reports, as one type per event id. [Mpv.events] emits these. */
public sealed interface MpvEvent {
    /** The core is closing. No event follows. */
    public data object Shutdown : MpvEvent
    /**
     * A log line. [prefix] names the part of mpv that wrote it.
     *
     * @property prefix The part of mpv that wrote the line.
     * @property level How important the line is.
     * @property text The line.
     */
    public data class LogMessage(val prefix: String, val level: MpvLogLevel, val text: String) : MpvEvent
    /**
     * The answer of an asynchronous read of a property.
     *
     * @property replyId The id that the call was made with.
     * @property error The error, or [MpvError.SUCCESS].
     * @property name The name of the property.
     * @property value The value, or [MpvNode.None] after an error.
     */
    public data class GetPropertyReply(val replyId: Long, val error: MpvError, val name: String, val value: MpvNode) : MpvEvent
    /**
     * The answer of an asynchronous write of a property.
     *
     * @property replyId The id that the call was made with.
     * @property error The error, or [MpvError.SUCCESS].
     */
    public data class SetPropertyReply(val replyId: Long, val error: MpvError) : MpvEvent
    /**
     * The answer of an asynchronous command.
     *
     * @property replyId The id that the call was made with.
     * @property error The error, or [MpvError.SUCCESS].
     * @property result What the command answered.
     */
    public data class CommandReply(val replyId: Long, val error: MpvError, val result: MpvNode) : MpvEvent
    /**
     * A file is about to load.
     *
     * @property playlistEntryId The id of the entry, as in [MpvPlaylistEntry.id].
     */
    public data class StartFile(val playlistEntryId: Long) : MpvEvent
    /**
     * A file ended, for the given [reason]. [fileError] is the text of the error, if there was one.
     *
     * @property reason Why the file ended.
     * @property fileError The text of the error.
     * @property playlistEntryId The id of the entry, as in [MpvPlaylistEntry.id].
     * @property playlistInsertId When the file was a playlist that took its place, the id of the first new entry.
     * @property playlistInsertNumEntries The number of those new entries.
     */
    public data class EndFile(val reason: EndFileReason, val fileError: String?, val playlistEntryId: Long, val playlistInsertId: Long, val playlistInsertNumEntries: Int) : MpvEvent
    /** The file loaded, and its tracks are known. */
    public data object FileLoaded : MpvEvent
    /**
     * A message from a script or a key binding.
     *
     * @property args The words of the message.
     */
    public data class ClientMessage(val args: List<String>) : MpvEvent
    /** The video format changed. */
    public data object VideoReconfig : MpvEvent
    /** The audio format changed. */
    public data object AudioReconfig : MpvEvent
    /** A seek started. */
    public data object Seek : MpvEvent
    /** Playback goes on after a seek or a start. */
    public data object PlaybackRestart : MpvEvent
    /**
     * An observed property changed.
     *
     * @property replyId The id that the observation was started with.
     * @property name The name of the property.
     * @property value The new value, or [MpvNode.None] when the property has none.
     */
    public data class PropertyChange(val replyId: Long, val name: String, val value: MpvNode) : MpvEvent
    /** Events were lost, because the app did not read them in time. */
    public data object QueueOverflow : MpvEvent
    /**
     * A hook waits for the app. [hookId] is what lets mpv go on.
     *
     * @property replyId The id that the hook was added with.
     * @property name The name of the hook, for example `on_load`.
     * @property hookId The id of this run.
     */
    public data class Hook(val replyId: Long, val name: String, val hookId: Long) : MpvEvent
    /**
     * An event that this library has no class for.
     *
     * @property id The `mpv_event_id` value.
     * @property node The content of the event.
     */
    public data class Unknown(val id: Int, val node: MpvNode) : MpvEvent
}
/** Why playback of a file ended. */
public enum class EndFileReason(override val mpvName: String) : MpvChoice {
    Eof("eof"),
    Stop("stop"),
    Quit("quit"),
    Error("error"),
    Redirect("redirect"),
    Unknown("unknown"),
}
/**
 * mpv's log levels. [numeric] is the `mpv_log_level` value.
 *
 * @property numeric The `mpv_log_level` value.
 */
public enum class MpvLogLevel(override val mpvName: String, public val numeric: Int) : MpvChoice {
    None("no", 0),
    Fatal("fatal", 10),
    Error("error", 20),
    Warn("warn", 30),
    Info("info", 40),
    Verbose("v", 50),
    Debug("debug", 60),
    Trace("trace", 70),
}
