// The class name of the releases before the common MpvSurface, so compiled callers still find it.
@file:JvmName("MpvSurfaceKt")

package io.github.yuroyami.libmpv.compose

import androidx.compose.foundation.AndroidExternalSurfaceZOrder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.yuroyami.kitecanvas.surface.SurfaceKind
import io.github.yuroyami.kitecanvas.surface.SurfaceZOrder
import io.github.yuroyami.kitecanvas.surface.compose.KiteSurface
import io.github.yuroyami.kitecanvas.surface.compose.SurfaceOptions
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.VideoOutput
import io.github.yuroyami.libmpv.view.MpvOptions
import io.github.yuroyami.libmpv.view.MpvSurfaceClient
import io.github.yuroyami.libmpv.view.SurfaceType

/** Shows the video on a SurfaceView, with the `gpu` output of mpv. */
@OptIn(InternalLibmpvKmpApi::class)
@Composable
public actual fun MpvSurface(mpv: Mpv, modifier: Modifier, overlay: (@Composable () -> Unit)?) {
    KiteSurface(remember(mpv) { MpvSurfaceClient(mpv, VideoOutput.Gpu) }, modifier, overlay = overlay)
}

/**
 * [MpvSurface] with the choices of Android. A KiteCanvas `KiteSurface` hosts the surface, and an [MpvSurfaceClient] gives it to
 * the core, as in `MpvView`. [surfaceType] is the same choice as [SurfaceType] documents: [SurfaceType.Surface]
 * is a SurfaceView (cheapest, cannot be transformed or sampled), [SurfaceType.Texture] is a TextureView (a real
 * node, one copy per frame). [zOrder] applies to the first only, [isOpaque] to both. A different [mpv] or [vo]
 * gets a new client, and the surface goes to the core with the new output.
 *
 * The overload that takes [MpvOptions] reads [vo] and [surfaceType] from the options that started
 * the core, so they are written once.
 */
@OptIn(InternalLibmpvKmpApi::class)
@Composable
public fun MpvSurface(
    mpv: Mpv,
    modifier: Modifier = Modifier,
    surfaceType: SurfaceType,
    vo: VideoOutput = VideoOutput.Gpu,
    isOpaque: Boolean = true,
    zOrder: AndroidExternalSurfaceZOrder = AndroidExternalSurfaceZOrder.Behind,
) {
    // KiteSurface gives the surface to a new client only after the old client got onSurfaceGone.
    val client = remember(mpv, vo) { MpvSurfaceClient(mpv, vo) }
    val surface = remember(surfaceType, zOrder, isOpaque) {
        // A TextureView has no z order.
        val order = if (surfaceType == SurfaceType.Surface) zOrder.toSurfaceZOrder() else SurfaceZOrder.Behind
        SurfaceOptions(kind = surfaceType.toSurfaceKind(), zOrder = order, isOpaque = isOpaque)
    }
    KiteSurface(client, modifier, surface)
}

/**
 * [MpvSurface] with the [MpvOptions.vo] and [MpvOptions.surfaceType] of [options]. Pass the options that
 * started [mpv], for example the ones given to `rememberMpv`, so the core and its surface agree.
 */
@Composable
public fun MpvSurface(
    mpv: Mpv,
    options: MpvOptions,
    modifier: Modifier = Modifier,
    isOpaque: Boolean = true,
    zOrder: AndroidExternalSurfaceZOrder = AndroidExternalSurfaceZOrder.Behind,
) {
    MpvSurface(mpv, modifier, options.surfaceType, options.vo, isOpaque, zOrder)
}

private fun SurfaceType.toSurfaceKind(): SurfaceKind = when (this) {
    SurfaceType.Surface -> SurfaceKind.Overlay
    SurfaceType.Texture -> SurfaceKind.Texture
}

private fun AndroidExternalSurfaceZOrder.toSurfaceZOrder(): SurfaceZOrder = when (this) {
    AndroidExternalSurfaceZOrder.MediaOverlay -> SurfaceZOrder.MediaOverlay
    AndroidExternalSurfaceZOrder.OnTop -> SurfaceZOrder.OnTop
    else -> SurfaceZOrder.Behind
}
