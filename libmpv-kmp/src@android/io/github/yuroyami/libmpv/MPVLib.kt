package io.github.yuroyami.libmpv

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.view.Surface
import java.util.concurrent.CopyOnWriteArrayList
import io.github.yuroyami.libmpv.MpvEvent as Event

/**
 * The mpv-android surface, kept so a 0.1.0 consumer moves by bumping a version. One process-wide
 * core, string options, typed property getters, observers by interface. Everything here is a
 * thin call into [Mpv]; new capability goes there, not here.
 *
 * As in 0.1.0, property changes, events and log lines arrive on the core's event thread, in mpv's
 * order, never on the main thread. Keep the callbacks short. An observer that throws is logged.
 */
@Deprecated("The mpv-android surface. Use Mpv: typed, per instance, with flows.")
public object MPVLib {
    private const val TAG = "libmpv-kmp"
    private var mpv: Mpv? = null
    private val observers = CopyOnWriteArrayList<EventObserver>()
    private val logObservers = CopyOnWriteArrayList<LogObserver>()

    private fun core(): Mpv = checkNotNull(mpv) { "MPVLib.create() first" }

    /** Creates the one core of this object. */
    public fun create(appctx: Context) {
        check(mpv == null) { "mpv is already initialized" }
        val core = Mpv.create(appctx)
        mpv = core
        core.addEventListener(::deliver)
        // As 0.1.0 did: log at the terminal's level, which msg-level decides, starting at v.
        core.requestTerminalDefaultLogs()
        core.setOption("msg-level", "all=v")
    }

    /** Starts the core. */
    public fun init() { core().initialize().getOrThrow() }

    /** Closes the core. [create] can make a new one after it. */
    public fun destroy() {
        val core = mpv ?: return
        core.close()
        mpv = null
    }

    /** Lets mpv draw into [surface]. */
    public fun attachSurface(surface: Surface) { core().attachSurface(surface, vo = core().getString("vo") ?: "gpu") }
    /** Takes the surface away from mpv and waits until mpv has let go of it. */
    public fun detachSurface() { core().detachSurface() }
    /** Runs a command. The first element of [cmd] is its name. */
    public fun command(cmd: Array<out String>) { core().command(*cmd) }
    /** Sets an option and returns 0, or the error code of mpv. */
    public fun setOptionString(name: String, value: String): Int = (core().setOption(name, value) as? MpvResult.Fail)?.error?.code ?: 0
    /** A picture of the video at most [dimension] pixels wide and high, or null. */
    public fun grabThumbnail(dimension: Int): Bitmap? = core().thumbnail(dimension).getOrNull()

    /** As in 0.1.0, which asked mpv for INT64: a double property comes back truncated. */
    public fun getPropertyInt(property: String): Int? = when (val node = core().getNode(property).getOrNull()) {
        is MpvNode.Int64 -> node.value.toInt()
        is MpvNode.Dbl -> node.value.toLong().toInt()
        else -> null
    }

    /** Sets a property to a whole number. */
    public fun setPropertyInt(property: String, value: Int) { core().setNode(property, MpvNode.Int64(value.toLong())) }
    /** Reads a property as a decimal number, or null. */
    public fun getPropertyDouble(property: String): Double? = core().getNode(property).getOrNull()?.asDouble()
    /** Sets a property to a decimal number. */
    public fun setPropertyDouble(property: String, value: Double) { core().setNode(property, MpvNode.Dbl(value)) }
    /** Reads a property as a boolean, or null. */
    public fun getPropertyBoolean(property: String): Boolean? = core().getNode(property).getOrNull()?.asBoolean()
    /** Sets a property to a boolean. */
    public fun setPropertyBoolean(property: String, value: Boolean) { core().setNode(property, MpvNode.Flag(value)) }
    /** Reads a property as text, or null. */
    public fun getPropertyString(property: String): String? = core().getString(property)
    /** Sets a property from text. */
    public fun setPropertyString(property: String, value: String) { core().setString(property, value) }

    /** Reports every change of [property] to the observers, in [format]. A format mpv refuses is logged, as in 0.1.0. */
    public fun observeProperty(property: String, format: Int) {
        val r = core().observeForListeners(property, format)
        if (r < 0) Log.e(TAG, "mpv_observe_property($property) format $format returned error ${MpvError.of(r)}")
    }

    /** Runs on the core's event thread for every event, the way 0.1.0's native event loop did. */
    private fun deliver(e: Event) {
        when (e) {
            is Event.LogMessage -> logMessage(e.prefix, e.level.numeric, e.text)
            is Event.PropertyChange -> if (e.replyId == 0L) when (val v = e.value) {
                MpvNode.None -> eventProperty(e.name)
                is MpvNode.Flag -> eventProperty(e.name, v.value)
                is MpvNode.Int64 -> eventProperty(e.name, v.value)
                is MpvNode.Dbl -> eventProperty(e.name, v.value)
                is MpvNode.Str -> eventProperty(e.name, v.value)
                else -> Unit // 0.1.0 skipped the node formats
            }
            else -> event(idOf(e))
        }
    }

    private fun idOf(e: Event): Int = when (e) {
        Event.Shutdown -> 1
        is Event.LogMessage -> 2
        is Event.GetPropertyReply -> 3
        is Event.SetPropertyReply -> 4
        is Event.CommandReply -> 5
        is Event.StartFile -> 6
        is Event.EndFile -> 7
        Event.FileLoaded -> 8
        is Event.ClientMessage -> 16
        Event.VideoReconfig -> 17
        Event.AudioReconfig -> 18
        Event.Seek -> 20
        Event.PlaybackRestart -> 21
        is Event.PropertyChange -> 22
        Event.QueueOverflow -> 24
        is Event.Hook -> 25
        is Event.Unknown -> e.id
    }

    /** Adds [o]. It gets every event from now on. */
    @JvmStatic public fun addObserver(o: EventObserver) { observers.add(o) }
    /** Removes [o]. */
    @JvmStatic public fun removeObserver(o: EventObserver) { observers.remove(o) }
    /** Adds [o]. It gets every log line from now on. */
    @JvmStatic public fun addLogObserver(o: LogObserver) { logObservers.add(o) }
    /** Removes [o]. */
    @JvmStatic public fun removeLogObserver(o: LogObserver) { logObservers.remove(o) }

    // 0.1.0's native code called these by name, so an app built against 0.1.0 may call them too.

    /** Sends a new value of [property] to every observer. */
    @JvmStatic public fun eventProperty(property: String, value: Long) { eachObserver { it.eventProperty(property, value) } }
    /** Sends a new value of [property] to every observer. */
    @JvmStatic public fun eventProperty(property: String, value: Boolean) { eachObserver { it.eventProperty(property, value) } }
    /** Sends a new value of [property] to every observer. */
    @JvmStatic public fun eventProperty(property: String, value: Double) { eachObserver { it.eventProperty(property, value) } }
    /** Sends a new value of [property] to every observer. */
    @JvmStatic public fun eventProperty(property: String, value: String) { eachObserver { it.eventProperty(property, value) } }
    /** Tells every observer that [property] has no value. */
    @JvmStatic public fun eventProperty(property: String) { eachObserver { it.eventProperty(property) } }
    /** Sends an event without data to every observer. */
    @JvmStatic public fun event(eventId: Int) { eachObserver { it.event(eventId) } }

    /** Sends a log line to every log observer. */
    @JvmStatic
    public fun logMessage(prefix: String, level: Int, text: String) {
        for (o in logObservers) {
            try { o.logMessage(prefix, level, text) } catch (t: Exception) { Log.e(TAG, "a LogObserver threw", t) }
        }
    }

    /** Calls every observer. One that throws is logged, and the others still run. */
    private inline fun eachObserver(call: (EventObserver) -> Unit) {
        for (o in observers) {
            try { call(o) } catch (t: Exception) { Log.e(TAG, "an EventObserver threw", t) }
        }
    }

    /** Gets the events of the core. */
    public interface EventObserver {
        /** An observed property has no value now. */
        public fun eventProperty(property: String)
        /** An observed property changed to a whole number. */
        public fun eventProperty(property: String, value: Long)
        /** An observed property changed to a boolean. */
        public fun eventProperty(property: String, value: Boolean)
        /** An observed property changed to a text. */
        public fun eventProperty(property: String, value: String)
        /** An observed property changed to a decimal number. */
        public fun eventProperty(property: String, value: Double)
        /** An event without data. [eventId] is one of [MpvEvent]. */
        public fun event(eventId: Int)
    }

    /** Gets the log lines of mpv. */
    public interface LogObserver {
        /** One log line. [level] is one of [MpvLogLevel], and [prefix] names the part of mpv that wrote it. */
        public fun logMessage(prefix: String, level: Int, text: String)
    }

    /** The `mpv_format` values, for [observeProperty]. */
    public object MpvFormat {
        /** No value. */
        public const val MPV_FORMAT_NONE: Int = 0
        /** A text. */
        public const val MPV_FORMAT_STRING: Int = 1
        /** A text for a reader, as mpv shows it on screen. */
        public const val MPV_FORMAT_OSD_STRING: Int = 2
        /** A boolean. */
        public const val MPV_FORMAT_FLAG: Int = 3
        /** A whole number. */
        public const val MPV_FORMAT_INT64: Int = 4
        /** A decimal number. */
        public const val MPV_FORMAT_DOUBLE: Int = 5
        /** A value of any type. */
        public const val MPV_FORMAT_NODE: Int = 6
        /** A list of values. */
        public const val MPV_FORMAT_NODE_ARRAY: Int = 7
        /** A map from names to values. */
        public const val MPV_FORMAT_NODE_MAP: Int = 8
        /** Raw bytes. */
        public const val MPV_FORMAT_BYTE_ARRAY: Int = 9
    }
    /** The `mpv_event_id` values [EventObserver.event] receives. */
    public object MpvEvent {
        /** Nothing happened before the time ran out. */
        public const val MPV_EVENT_NONE: Int = 0
        /** The core is closing. */
        public const val MPV_EVENT_SHUTDOWN: Int = 1
        /** A log line. */
        public const val MPV_EVENT_LOG_MESSAGE: Int = 2
        /** The answer of an asynchronous read of a property. */
        public const val MPV_EVENT_GET_PROPERTY_REPLY: Int = 3
        /** The answer of an asynchronous write of a property. */
        public const val MPV_EVENT_SET_PROPERTY_REPLY: Int = 4
        /** The answer of an asynchronous command. */
        public const val MPV_EVENT_COMMAND_REPLY: Int = 5
        /** A file is about to load. */
        public const val MPV_EVENT_START_FILE: Int = 6
        /** A file ended. */
        public const val MPV_EVENT_END_FILE: Int = 7
        /** A file loaded, and its tracks are known. */
        public const val MPV_EVENT_FILE_LOADED: Int = 8

        /** The core has no file and waits for one. */
        @Deprecated("Deprecated by mpv; not sent by current cores.")
        public const val MPV_EVENT_IDLE: Int = 11

        /** A video frame was shown. */
        @Deprecated("Deprecated by mpv; not sent by current cores.")
        public const val MPV_EVENT_TICK: Int = 14
        /** A message from a script or a key binding. */
        public const val MPV_EVENT_CLIENT_MESSAGE: Int = 16
        /** The video format changed. */
        public const val MPV_EVENT_VIDEO_RECONFIG: Int = 17
        /** The audio format changed. */
        public const val MPV_EVENT_AUDIO_RECONFIG: Int = 18
        /** A seek started. */
        public const val MPV_EVENT_SEEK: Int = 20
        /** Playback goes on after a seek or a start. */
        public const val MPV_EVENT_PLAYBACK_RESTART: Int = 21
        /** An observed property changed. */
        public const val MPV_EVENT_PROPERTY_CHANGE: Int = 22
        /** Events were lost, because the app did not read them in time. */
        public const val MPV_EVENT_QUEUE_OVERFLOW: Int = 24
        /** A hook waits for the app. */
        public const val MPV_EVENT_HOOK: Int = 25
    }
    /** The `mpv_log_level` values [LogObserver.logMessage] receives. */
    public object MpvLogLevel {
        /** No log lines. */
        public const val MPV_LOG_LEVEL_NONE: Int = 0
        /** Failures that end the core. */
        public const val MPV_LOG_LEVEL_FATAL: Int = 10
        /** Errors. */
        public const val MPV_LOG_LEVEL_ERROR: Int = 20
        /** Warnings. */
        public const val MPV_LOG_LEVEL_WARN: Int = 30
        /** Information for the user. */
        public const val MPV_LOG_LEVEL_INFO: Int = 40
        /** More detail. */
        public const val MPV_LOG_LEVEL_V: Int = 50
        /** Detail for debugging. */
        public const val MPV_LOG_LEVEL_DEBUG: Int = 60
        /** Every detail. */
        public const val MPV_LOG_LEVEL_TRACE: Int = 70
    }
}
