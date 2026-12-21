package io.github.yuroyami.libmpv.compose

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.VideoOutput
import io.github.yuroyami.libmpv.attachedSurface
import io.github.yuroyami.libmpv.create
import io.github.yuroyami.libmpv.getOrNull
import io.github.yuroyami.libmpv.getOrThrow
import io.github.yuroyami.libmpv.view.MpvOptions
import io.github.yuroyami.libmpv.view.SurfaceType
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.Timeout
import org.junit.runner.RunWith

/**
 * `MpvSurface` with a playing file, for both surface kinds. The surface gives the core a picture, leaving the
 * composition detaches it, coming back attaches it again, and the picture survives the activity being made again.
 *
 * From API 29 on, an emulator never finishes mpv's GL context while a file plays, so the test skips itself on
 * those emulators and runs on phones and on the API 28 emulator.
 */
@OptIn(InternalLibmpvKmpApi::class)
@RunWith(AndroidJUnit4::class)
class MpvSurfaceTest {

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
    fun aSurfaceViewShowsThePictureAndLetsGoOfIt() = play(SurfaceType.Surface)

    @Test
    fun aTextureViewShowsThePictureAndLetsGoOfIt() = play(SurfaceType.Texture)

    private fun play(type: SurfaceType) {
        if (emulatorGpuWedges) {
            Log.i("libmpv-kmp", "skipped the $type MpvSurface test: this emulator's GPU wedges in mpv")
            return
        }
        val video = TestVideo.writeTo(context.cacheDir)
        val options = MpvOptions(ao = "null", surfaceType = type, vo = VideoOutput.Gpu, extra = mapOf("loop-file" to "inf"))
        val mpv = Mpv.create(context)
        try {
            options.start(mpv)
            val shown = mutableStateOf(true)
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { show(it, mpv, options, shown) }
                mpv.command(MpvCommands.loadFile(video.absolutePath)).getOrThrow()
                awaitPicture(mpv, "the first picture")

                scenario.onActivity { shown.value = false }
                await("the surface detached after MpvSurface left") { mpv.attachedSurface == null }

                scenario.onActivity { shown.value = true }
                awaitPicture(mpv, "the picture after MpvSurface came back")

                // A configuration change disposes the old composition and starts a new one.
                scenario.recreate()
                scenario.onActivity { show(it, mpv, options, shown) }
                awaitPicture(mpv, "the picture after the activity was made again")
            }
        } finally {
            mpv.close()
        }
    }

    private fun show(activity: ComponentActivity, mpv: Mpv, options: MpvOptions, shown: androidx.compose.runtime.State<Boolean>) {
        activity.setContent {
            if (shown.value) MpvSurface(mpv, options, Modifier.fillMaxSize())
        }
    }

    /** Waits until the core has a surface, draws with `vo=gpu`, and the position moves by a quarter second. */
    private fun awaitPicture(mpv: Mpv, what: String) {
        await("$what: a surface and vo gpu") {
            mpv.attachedSurface != null && mpv.getString("current-vo") == VideoOutput.Gpu.value
        }
        // The file can still be loading when the vo is up, so the first position read can be null.
        var start: Double? = null
        await("$what: the position moving on") {
            val now = mpv[MpvProperties.TimePos].getOrNull()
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

    private fun await(what: String, check: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_S)
        while (System.nanoTime() < deadline) {
            if (check()) return
            Thread.sleep(POLL_MS)
        }
        throw AssertionError("timed out waiting for $what")
    }

    private companion object {
        const val TIMEOUT_S = 20L
        const val POLL_MS = 100L
    }
}
