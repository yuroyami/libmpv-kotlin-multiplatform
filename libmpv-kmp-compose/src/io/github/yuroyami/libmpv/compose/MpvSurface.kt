package io.github.yuroyami.libmpv.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.yuroyami.libmpv.Mpv

/**
 * Shows the video of [mpv] in Compose, on a native surface that a KiteCanvas composable hosts.
 *
 * ```kotlin
 * val mpv = rememberMpv { it.setOption("keep-open", "yes").getOrThrow() }
 * MpvSurface(mpv, Modifier.fillMaxSize()) { Controls(mpv) }
 * ```
 *
 * - On Android, mpv draws into a SurfaceView. An overload that takes a `surfaceType` has the other choices.
 * - On iOS and the desktop JVM, mpv draws with OpenGL. When OpenGL does not start, the surface shows pixel frames, which
 *   the CPU draws. `MpvView` of `libmpv-kmp-view` describes what each system needs.
 * - On native macOS, Compose cannot host a native view. The composable keeps its size and shows only the [overlay]. Use
 *   `MpvCanvas` of `libmpv-kmp-canvas` there.
 *
 * The video is not Compose content, so clip, alpha and rotation do not apply to it. [mpv] has to be initialised, and one
 * core takes one surface at a time. The core plays on when the composable leaves, and the picture comes back with it.
 *
 * @param overlay Content over the video, for example the controls of a player. On the desktop JVM, use it instead of
 *   content that you place over the surface, which the video would hide.
 */
@Composable
public expect fun MpvSurface(
    mpv: Mpv,
    modifier: Modifier = Modifier,
    overlay: (@Composable () -> Unit)? = null,
)
