package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import io.github.yuroyami.libmpv.view.MpvOptions
import io.github.yuroyami.libmpv.view.MpvView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * [MpvView] inside a composition, for an app that wants the view's conveniences (`paused`,
 * `seek`, `tracks`) rather than a bare surface. The core starts on a background thread through
 * [MpvView.prepare], and [onReady] receives the view once that core is attached. The view is
 * destroyed when the composition leaves, and a core that was still starting then is closed.
 * [options] are read once.
 *
 * Use [MpvSurface] instead when the app drives an [io.github.yuroyami.libmpv.Mpv] itself: it
 * needs no View at all.
 */
@Composable
public fun MpvPlayer(
    modifier: Modifier = Modifier,
    options: MpvOptions = MpvOptions(),
    onReady: (MpvView) -> Unit = {},
) {
    var view by remember { mutableStateOf<MpvView?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { context -> MpvView(context).also { view = it } },
        onRelease = { it.destroy() },
    )
    val current = view ?: return
    LaunchedEffect(current) {
        // Not cancellable, so a core that has started is never dropped on the way back.
        val prepared = withContext(NonCancellable + Dispatchers.Default) { current.prepare(options) }
        if (!isActive) {
            prepared.close()
            return@LaunchedEffect
        }
        current.attach(prepared)
        onReady(current)
    }
}
