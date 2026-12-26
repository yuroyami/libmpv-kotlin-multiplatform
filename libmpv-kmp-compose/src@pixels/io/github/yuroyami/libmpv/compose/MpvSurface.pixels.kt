package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.yuroyami.kitecanvas.surface.compose.KiteGlSurface
import io.github.yuroyami.kitecanvas.surface.compose.KiteSurface
import io.github.yuroyami.kitecanvas.surface.compose.SurfaceOptions
import io.github.yuroyami.kitecanvas.surface.compose.hasGlSurface
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.view.MpvGlClient
import io.github.yuroyami.libmpv.view.MpvPixelClient
import io.github.yuroyami.libmpv.view.MpvViewStats
import kotlinx.coroutines.flow.first

/** Draws with OpenGL, and changes to pixel frames when OpenGL has no host or does not start. */
@Composable
public actual fun MpvSurface(mpv: Mpv, modifier: Modifier, overlay: (@Composable () -> Unit)?) {
    MpvSurface(mpv, modifier, overlay, useGl = hasGlSurface, onStats = {})
}

/** [MpvSurface] with the choice of the renderer, and the counters of the active one for the tests. */
@Composable
internal fun MpvSurface(
    mpv: Mpv,
    modifier: Modifier,
    overlay: (@Composable () -> Unit)?,
    useGl: Boolean,
    onStats: (() -> MpvViewStats) -> Unit,
) {
    // A new core is a new surface: its clients start again with OpenGL.
    key(mpv) {
        PauseInBackground(mpv)
        var glFailure by remember { mutableStateOf<String?>(null) }
        if (useGl && glFailure == null) {
            val client = remember { MpvGlClient(mpv).also { onStats { it.stats.value } } }
            LaunchedEffect(client) {
                glFailure = client.stats.first { it.failure != null }.failure
            }
            KiteGlSurface(client, modifier, overlay = overlay)
        } else {
            PixelSurface(mpv, modifier, overlay, glFailure, onStats)
        }
    }
}

@Composable
private fun PixelSurface(
    mpv: Mpv,
    modifier: Modifier,
    overlay: (@Composable () -> Unit)?,
    fallbackReason: String?,
    onStats: (() -> MpvViewStats) -> Unit,
) {
    // A core takes one renderer at a time. An effect runs after the surface that this one replaces is gone.
    var client by remember { mutableStateOf<MpvPixelClient?>(null) }
    DisposableEffect(Unit) {
        val started = MpvPixelClient(mpv)
        onStats { started.stats.value.copy(fallbackReason = fallbackReason) }
        client = started
        onDispose { started.close() }
    }
    client?.let { KiteSurface(it, modifier, pixelSurfaceOptions, overlay) }
}

/** The surface that [MpvPixelClient] draws on. */
internal expect val pixelSurfaceOptions: SurfaceOptions

/** Turns the video track off while the system allows no drawing. */
@Composable
internal expect fun PauseInBackground(mpv: Mpv)
