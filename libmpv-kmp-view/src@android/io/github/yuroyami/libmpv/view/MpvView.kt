package io.github.yuroyami.libmpv.view

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.AttributeSet
import android.view.WindowManager
import android.widget.FrameLayout
import io.github.yuroyami.kitecanvas.surface.KiteSurfaceView
import io.github.yuroyami.kitecanvas.surface.SurfaceKind
import io.github.yuroyami.libmpv.*
import kotlinx.coroutines.flow.StateFlow
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi

@OptIn(InternalLibmpvKmpApi::class)
/**
 * A view that shows mpv's output. A KiteCanvas `KiteSurfaceView` hosts the surface, and an
 * [MpvSurfaceClient] gives it to the core.
 *
 * [initialize], then [playFile]. The core is [mpv]; the typed API is there for everything this
 * class does not wrap. One core per view; [destroy] closes it. Every member runs on the main
 * thread, except [prepare]. The surface is a `SurfaceView` or a `TextureView` by
 * [MpvOptions.surfaceType]; read [SurfaceType] before choosing.
 *
 * Starting a core takes long enough on a slow device to freeze the picture and every key. To keep
 * that off the main thread, call [prepare] on another thread, then [attach] on the main thread.
 */
public class MpvView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {

    /** The core of this view, or null before [initialize] and after [destroy]. */
    public var mpv: Mpv? = null
        private set

    private var options: MpvOptions = MpvOptions()
    private var host: KiteSurfaceView? = null

    /**
     * Starts [core] with [options] and installs the surface child, on the main thread. Calling it on
     * a running view closes the old core first and hands the surface it already has to the new
     * one. When the start fails, [core] is closed and the view is left with no core.
     */
    public fun initialize(options: MpvOptions = MpvOptions(), core: Mpv = Mpv.create(context.applicationContext)) {
        closeCurrentCore()
        attach(prepare(options, core))
    }

    /**
     * Starts [core] with [options] for a later [attach], through [MpvOptions.start]: it applies the options and
     * runs `mpv_initialize`, which loads the configuration and starts the core's threads. It touches no
     * view, so it may run on any thread, and it should not run on the main thread. When the start
     * fails, [core] is closed and the exception is thrown. A prepared core that is never attached
     * must be closed with [PreparedCore.close].
     */
    public fun prepare(options: MpvOptions = MpvOptions(), core: Mpv = Mpv.create(context.applicationContext)): PreparedCore {
        val started = options.let { if (it.displayFps == null) it.copy(displayFps = displayRefreshRate()) else it }
        try {
            started.start(core)
        } catch (t: Throwable) {
            core.closeInBackground()
            throw t
        }
        return PreparedCore(core, started)
    }

    /**
     * Makes [prepared] this view's core and installs the surface child, on the main thread. A
     * running view closes its old core first and hands the surface it already has to the new one.
     */
    public fun attach(prepared: PreparedCore) {
        closeCurrentCore()
        this.options = prepared.options
        mpv = prepared.core
        installSurfaceChild()
    }

    /** Starts [pathOrUrl] and answers the id of its playlist entry. Fine before the surface exists: the core starts with `vo=null`, and the surface brings the picture. */
    public fun playFile(pathOrUrl: String, mode: LoadFileMode = LoadFileMode.Replace): MpvResult<Long> =
        checkNotNull(mpv) { "initialize() first" }.command(MpvCommands.loadFile(pathOrUrl, mode))

    /** Detaches the surface, removes the child, and closes the core on a thread of its own. Safe to call twice. */
    public fun destroy() {
        // Clearing the client detaches the surface from the core before the core closes.
        host?.client = null
        removeAllViews()
        host = null
        mpv?.closeInBackground()
        mpv = null
    }

    private fun core(): Mpv = checkNotNull(mpv) { "initialize() first" }

    /** Takes the surface from the running core, if any, and closes that core on a thread of its own. */
    private fun closeCurrentCore() {
        val old = mpv ?: return
        host?.client = null
        mpv = null
        old.closeInBackground()
    }

    /** True while playback is paused. */
    public var paused: Boolean
        get() = core()[MpvProperties.Pause].getOrNull() ?: false
        set(value) { core()[MpvProperties.Pause] = value }

    /** Seconds, sub-second precise; null before the first frame. Setting it seeks exactly. */
    public var timePos: Double?
        get() = core()[MpvProperties.TimePos].getOrNull()
        set(value) { if (value != null) core()[MpvProperties.TimePos] = value }

    /** The length of the file in seconds, or null while it is not known. */
    public val duration: Double? get() = core()[MpvProperties.Duration].getOrNull()

    /** The playback speed. 1.0 is normal. */
    public var speed: Double
        get() = core()[MpvProperties.Speed].getOrNull() ?: 1.0
        set(value) { core()[MpvProperties.Speed] = value }

    /** The volume in percent. 100 is the original level. */
    public var volume: Double
        get() = core()[MpvProperties.Volume].getOrNull() ?: 100.0
        set(value) { core()[MpvProperties.Volume] = value }

    /** True while the sound is muted. */
    public var muted: Boolean
        get() = core()[MpvProperties.Mute].getOrNull() ?: false
        set(value) { core()[MpvProperties.Mute] = value }

    /** The audio track to play. */
    public var audioTrack: TrackSelection
        get() = core()[MpvProperties.Aid].getOrNull() ?: TrackSelection.Auto
        set(value) { core()[MpvProperties.Aid] = value }

    /** The subtitle track to show. */
    public var subtitleTrack: TrackSelection
        get() = core()[MpvProperties.Sid].getOrNull() ?: TrackSelection.Auto
        set(value) { core()[MpvProperties.Sid] = value }

    /** The tracks of the file, or an empty list before one is loaded. */
    public val tracks: List<MpvTrack> get() = core()[MpvProperties.TrackList].getOrNull().orEmpty()
    /** The chapters of the file, or an empty list. */
    public val chapters: List<MpvChapter> get() = core()[MpvProperties.ChapterList].getOrNull().orEmpty()
    /** The hardware decoder in use, or `no`. */
    public val hwdecActive: String get() = core()[MpvProperties.HwdecCurrent].getOrNull() ?: "no"
    /** The playback state of the core, or null before the view has one. */
    public val playback: StateFlow<MpvPlaybackState>? get() = mpv?.playback

    /** Seeks by [seconds], or to them, as [mode] says. */
    public fun seek(seconds: Double, mode: SeekMode = SeekMode.Relative, precision: SeekPrecision = SeekPrecision.Exact): MpvResult<Unit> =
        core().command(MpvCommands.seek(seconds, mode, precision))

    /** A picture of the current frame. */
    public fun screenshot(): MpvResult<Bitmap> = core().screenshot()

    /**
     * The panel's refresh rate, or null when this context has no display. An application context
     * has none, and asking one for a display throws rather than answering.
     */
    private fun displayRefreshRate(): Double? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.refreshRate?.toDouble()
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.refreshRate.toDouble()
        }
    }.getOrNull()

    /** Gives the surface to the core. A host of the wrong kind is replaced; one of the right kind keeps its surface. */
    private fun installSurfaceChild() {
        val core = core()
        val kind = options.surfaceType.kind
        val existing = host?.takeIf { it.kind == kind } ?: KiteSurfaceView(context, kind).also { next ->
            host?.client = null
            removeAllViews()
            addView(next, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            host = next
        }
        existing.client = MpvSurfaceClient(core, options.vo)
    }
}

/** A core that [MpvView.prepare] started, waiting for [MpvView.attach]. */
@OptIn(InternalLibmpvKmpApi::class)
public class PreparedCore internal constructor(
    /** The started core. */
    public val core: Mpv,
    internal val options: MpvOptions,
) : AutoCloseable {
    /** Closes a core that no view attached, on a thread of its own. */
    override fun close() {
        core.closeInBackground()
    }
}
