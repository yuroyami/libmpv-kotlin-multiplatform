package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import io.github.yuroyami.kitecanvas.surface.LayerKind
import io.github.yuroyami.kitecanvas.surface.compose.SurfaceOptions
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.view.VideoTrackInBackground

internal actual val pixelSurfaceOptions: SurfaceOptions = SurfaceOptions(LayerKind.Plain)

/** The rule of `MpvView`: iOS allows no drawing in the background. */
@OptIn(InternalLibmpvKmpApi::class)
@Composable
internal actual fun PauseInBackground(mpv: Mpv) {
    DisposableEffect(mpv) {
        val rule = VideoTrackInBackground(mpv)
        onDispose { rule.close() }
    }
}
