package io.github.yuroyami.libmpv.view

import android.os.Build
import android.view.Surface
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvProperties
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Asks Android for a display rate that suits the frame rate of the video, on API 30 and later (#63). A 24 fps file
 * on a 60 Hz panel then plays on a multiple of 24 where the panel has one. Only seamless switches are allowed.
 */
internal class FrameRateHint(private val mpv: Mpv) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var surface: Surface? = null
    private var job: Job? = null

    /** Follows `container-fps` for [target] until [stop]. */
    fun start(target: Surface) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        synchronized(lock) {
            job?.cancel()
            surface = target
            job = scope.launch {
                try {
                    mpv.observe(MpvProperties.ContainerFps).collect { fps -> apply(target, fps) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A core that closes ends the observation; the hint is only a hint.
                }
            }
        }
    }

    /** Clears the request on [target], while the surface still exists. */
    fun stop(target: Surface) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        synchronized(lock) {
            if (surface !== target) return
            job?.cancel()
            job = null
            setRate(target, 0f)
            surface = null
        }
    }

    private fun apply(target: Surface, fps: Double?) {
        synchronized(lock) {
            // A value that arrives after stop() must not touch a surface that is gone.
            if (surface !== target) return
            setRate(target, if (fps != null && fps > 0) fps.toFloat() else 0f)
        }
    }

    private fun setRate(target: Surface, fps: Float) {
        // A surface that its host released throws; there is nothing left to ask then.
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                target.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                target.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
            }
        }
    }
}
