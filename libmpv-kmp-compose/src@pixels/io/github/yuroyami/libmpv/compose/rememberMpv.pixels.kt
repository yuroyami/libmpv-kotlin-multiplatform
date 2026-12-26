package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.getOrThrow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Creates the core, runs [configure], then initialises the core. */
@Composable
public actual fun rememberMpv(configure: (Mpv) -> Unit): Mpv = remember { RememberedMpv(configure) }.mpv

/** A DisposableEffect never runs for an abandoned composition. A RememberObserver hears about it. */
private class RememberedMpv(configure: (Mpv) -> Unit) : RememberObserver {
    val mpv: Mpv = Mpv.create().also { core ->
        try {
            configure(core)
            core.initialize().getOrThrow()
        } catch (cause: Throwable) {
            core.close()
            throw cause
        }
    }

    override fun onRemembered() = Unit
    override fun onForgotten() = closeLater()
    override fun onAbandoned() = closeLater()

    /** Closing waits for mpv to stop, which a stuck stream can delay. The main thread must not wait for it. */
    private fun closeLater() {
        CoroutineScope(Dispatchers.Default).launch { mpv.close() }
    }
}
