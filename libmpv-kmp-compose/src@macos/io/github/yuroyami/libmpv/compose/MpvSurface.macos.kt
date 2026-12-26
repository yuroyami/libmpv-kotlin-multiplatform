package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import io.github.yuroyami.kitecanvas.surface.compose.SurfaceOptions
import io.github.yuroyami.libmpv.Mpv

internal actual val pixelSurfaceOptions: SurfaceOptions = SurfaceOptions.Default

/** A desktop app draws in the background too. */
@Composable
internal actual fun PauseInBackground(mpv: Mpv) = Unit
