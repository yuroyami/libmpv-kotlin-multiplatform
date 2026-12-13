package io.github.yuroyami.libmpv.compose

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.create
import io.github.yuroyami.libmpv.view.MpvOptions
import io.github.yuroyami.libmpv.view.closeInBackground
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Where a core of [rememberMpvStartup] is: still starting, ready, or failed. */
public sealed interface MpvStartup {
    /** The core is starting on a background thread. */
    public data object Starting : MpvStartup

    /** The core is initialised and belongs to the composition. */
    public class Ready(
        /** The started core. */
        public val mpv: Mpv,
    ) : MpvStartup

    /** The core did not start. It is already closed. */
    public class Failed(
        /** Why: an option that mpv refused, or a failed `mpv_initialize`. */
        public val cause: Throwable,
    ) : MpvStartup
}

/**
 * One core for the life of the composition, started on a background thread, so the UI does not wait for
 * `mpv_initialize`. The answer is [MpvStartup.Starting] first, then [MpvStartup.Ready] or [MpvStartup.Failed].
 * The core closes on a thread of its own when the composition forgets it. A start that is still running then
 * closes its core once it ends. [options] are read once, through [MpvOptions.start].
 *
 * [rememberMpv] is the same with a start on the calling thread.
 */
@Composable
public fun rememberMpvStartup(options: MpvOptions = MpvOptions()): MpvStartup {
    val context = LocalContext.current.applicationContext
    return remember { StartingMpv(context, options) }.state.value
}

/** Starts in onRemembered, so an abandoned composition never makes a core. */
@OptIn(InternalLibmpvKmpApi::class)
private class StartingMpv(private val context: Context, private val options: MpvOptions) : RememberObserver {
    val state = mutableStateOf<MpvStartup>(MpvStartup.Starting)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val forgotten = AtomicBoolean(false)

    override fun onRemembered() {
        scope.launch {
            val core = try {
                Mpv.create(context)
            } catch (t: Throwable) {
                state.value = MpvStartup.Failed(t)
                return@launch
            }
            try {
                options.start(core)
            } catch (t: Throwable) {
                core.closeInBackground()
                state.value = MpvStartup.Failed(t)
                return@launch
            }
            // The composition can forget the core while it starts; the check and the state change are one step.
            synchronized(forgotten) {
                if (forgotten.get()) core.closeInBackground() else state.value = MpvStartup.Ready(core)
            }
        }
    }

    override fun onForgotten() {
        val ready = synchronized(forgotten) {
            forgotten.set(true)
            state.value as? MpvStartup.Ready
        }
        ready?.mpv?.closeInBackground()
        scope.cancel()
    }

    override fun onAbandoned() = scope.cancel()
}
