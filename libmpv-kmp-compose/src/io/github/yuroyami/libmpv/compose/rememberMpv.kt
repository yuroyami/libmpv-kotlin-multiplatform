package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import io.github.yuroyami.libmpv.Mpv

/**
 * One initialised core for the life of the composition. [configure] sets the options of the new core before it starts. It
 * runs once, so a later change does not reach the core. On Android, the defaults of `MpvOptions` apply first.
 *
 * The core closes on a background thread when the composition forgets it, and also when Compose abandons the composition
 * before it commits. An error in [configure] closes the core and reaches the caller.
 */
@Composable
public expect fun rememberMpv(configure: (Mpv) -> Unit): Mpv
