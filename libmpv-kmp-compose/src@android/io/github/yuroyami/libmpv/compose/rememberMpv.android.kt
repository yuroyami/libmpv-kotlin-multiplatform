// The class name of the releases before the common rememberMpv, so compiled callers still find it.
@file:JvmName("RememberMpvKt")

package io.github.yuroyami.libmpv.compose

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.create
import io.github.yuroyami.libmpv.view.MpvOptions
import io.github.yuroyami.libmpv.view.closeInBackground

/**
 * One initialised core for the life of the composition. It closes on a thread of its own when the
 * composition forgets it, and also when Compose abandons the composition before it commits.
 * [options] are read once, when the core starts; a later change does not reach it. Give the same
 * options to `MpvSurface(mpv, options)`, so the surface uses their `vo` and `surfaceType`.
 */
@Composable
public fun rememberMpv(options: MpvOptions = MpvOptions()): Mpv {
    val context = LocalContext.current.applicationContext
    return remember { RememberedMpv(context) { core -> options.start(core) } }.mpv
}

/** Creates the core with the application context and the defaults of [MpvOptions], then runs [configure] and starts it. */
@OptIn(InternalLibmpvKmpApi::class)
@Composable
public actual fun rememberMpv(configure: (Mpv) -> Unit): Mpv {
    val context = LocalContext.current.applicationContext
    return remember { RememberedMpv(context) { core -> MpvOptions().start(core, configure) } }.mpv
}

/** A DisposableEffect never runs for an abandoned composition; a RememberObserver hears about it. */
@OptIn(InternalLibmpvKmpApi::class)
private class RememberedMpv(context: Context, start: (Mpv) -> Unit) : RememberObserver {
    val mpv: Mpv = Mpv.create(context).also { core ->
        try {
            start(core)
        } catch (t: Throwable) {
            core.close()
            throw t
        }
    }

    override fun onRemembered() = Unit
    override fun onForgotten() = mpv.closeInBackground()
    override fun onAbandoned() = mpv.closeInBackground()
}
