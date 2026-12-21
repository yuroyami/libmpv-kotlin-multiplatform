package io.github.yuroyami.libmpv.view

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.VideoOutput
import io.github.yuroyami.libmpv.attachedSurface
import io.github.yuroyami.libmpv.getOrNull
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.Timeout
import org.junit.runner.RunWith

/**
 * A playing view through four rotations, for both surface kinds. Each rotation makes the activity
 * again, and the view moves into the new one, as an app does that keeps its player. After each
 * rotation the core has a surface again, draws with `vo=gpu`, and the position moves on.
 *
 * From API 29 on, an emulator never finishes mpv's GL context while a file plays, and
 * `vo=mediacodec_embed` stalls the core there too. The test skips itself on those emulators and runs
 * on phones and on the API 21 and 28 emulators.
 */
@OptIn(InternalLibmpvKmpApi::class)
@RunWith(AndroidJUnit4::class)
class MpvViewRotationTest {

    @get:Rule
    val timeout: Timeout = Timeout.builder()
        .withTimeout(180, TimeUnit.SECONDS)
        .withLookingForStuckThread(true)
        .build()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val emulatorGpuWedges: Boolean =
        (Build.HARDWARE == "goldfish" || Build.HARDWARE == "ranchu" || Build.FINGERPRINT.contains("generic")) &&
            Build.VERSION.SDK_INT >= 29

    @Test
    fun aPlayingSurfaceViewKeepsItsPictureThroughFourRotations() = rotate(SurfaceType.Surface)

    @Test
    fun aPlayingTextureViewKeepsItsPictureThroughFourRotations() = rotate(SurfaceType.Texture)

    private fun rotate(type: SurfaceType) {
        if (emulatorGpuWedges) {
            Log.i("libmpv-kmp", "skipped the $type rotation test: this emulator's GPU wedges in mpv")
            return
        }
        val video = TestVideo.writeTo(context.cacheDir)
        val vo = VideoOutput.Gpu
        val options = MpvOptions(ao = "null", surfaceType = type, vo = vo, extra = mapOf("loop-file" to "inf"))
        // androidx.test declares this activity in its own manifest, so the test APK needs none.
        val intent = Intent(Intent.ACTION_MAIN)
            .setClassName(context, "androidx.test.core.app.InstrumentationActivityInvoker\$EmptyActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            lateinit var view: MpvView
            lateinit var shown: Activity
            scenario.onActivity { activity ->
                shown = activity
                view = MpvView(activity)
                view.initialize(options)
                activity.setContentView(view)
                view.playFile(video.absolutePath)
            }
            val mpv = assertNotNull(view.mpv)
            try {
                awaitPicture(mpv, vo, "the first picture")
                repeat(ROTATIONS) { turn ->
                    val before = shown
                    scenario.onActivity {
                        it.requestedOrientation = if (turn % 2 == 0) {
                            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                    }
                    await("the activity made again for rotation ${turn + 1}") {
                        var again = false
                        scenario.onActivity { if (it !== before) { shown = it; again = true } }
                        again
                    }
                    scenario.onActivity { activity ->
                        (view.parent as? ViewGroup)?.removeView(view)
                        activity.setContentView(view)
                    }
                    awaitPicture(mpv, vo, "the picture after rotation ${turn + 1}")
                }
            } finally {
                scenario.onActivity {
                    it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    view.destroy()
                }
            }
        }
    }

    /** Waits until the core has a surface, draws with [vo], and the position moves by a quarter second. */
    private fun awaitPicture(mpv: Mpv, vo: VideoOutput, what: String) {
        await("$what: a surface and vo ${vo.value}") {
            mpv.attachedSurface != null && mpv.getString("current-vo") == vo.value
        }
        // The file can still be loading when the vo is up, so the first position read can be null.
        var start: Double? = null
        await("$what: the position moving on") {
            val now = position(mpv)
            if (start == null) {
                start = now
                return@await false
            }
            val from = start!!
            // The clip loops every two seconds, so a smaller position also means playback went on.
            now != null && (now > from + 0.25 || now < from - 0.25)
        }
        assertTrue(mpv.attachedSurface != null, "$what: the surface went away again")
    }

    private fun position(mpv: Mpv): Double? = mpv[MpvProperties.TimePos].getOrNull()

    private fun await(what: String, check: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_S)
        while (System.nanoTime() < deadline) {
            if (check()) return
            Thread.sleep(POLL_MS)
        }
        throw AssertionError("timed out waiting for $what")
    }

    private companion object {
        const val ROTATIONS = 4
        const val TIMEOUT_S = 20L
        const val POLL_MS = 100L
    }
}
