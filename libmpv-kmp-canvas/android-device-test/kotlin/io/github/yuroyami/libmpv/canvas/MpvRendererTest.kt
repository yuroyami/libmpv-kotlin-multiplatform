package io.github.yuroyami.libmpv.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import io.github.yuroyami.kitecanvas.pixels.ExperimentalKiteCanvasApi
import io.github.yuroyami.libmpv.HwdecMode
import io.github.yuroyami.libmpv.KeepOpenMode
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.create
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.MpvEvent
import io.github.yuroyami.libmpv.MpvLogLevel
import io.github.yuroyami.libmpv.MpvProperties
import io.github.yuroyami.libmpv.getOrNull
import io.github.yuroyami.libmpv.getOrThrow
import io.github.yuroyami.libmpv.view.MpvOptions
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import org.junit.rules.Timeout
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.fail
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MpvRendererTest {

    // A test that hangs must fail with a stack trace, not stall the CI job until its time limit.
    @get:Rule
    val timeout: Timeout = Timeout.builder()
        .withTimeout(120, TimeUnit.SECONDS)
        .withLookingForStuckThread(true)
        .build()

    @Test
    fun rendersFramesOfTheTestPattern(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val asset = TestVideo.writeTo(context.cacheDir)
        val mpv = Mpv.create(context)
        // keep-open defaults to Yes, which holds the last frame and never ends the file; this test
        // waits for the end, so it asks for the other behaviour.
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.No).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val renderer = MpvRenderer(mpv)
        renderer.requestSize(320, 240)
        mpv.command(MpvCommands.loadFile(asset.absolutePath)).getOrThrow()
        withTimeoutOrNull(30_000) { mpv.events.first { it is MpvEvent.EndFile } }
            ?: fail("the file never ended")
        val stats = renderer.stats.value
        assertTrue(stats.framesRendered >= 30, "rendered ${stats.framesRendered}")
        renderer.close()
        mpv.close()
    }

    @Test
    fun aPublishedFrameIsNotBlack(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.Yes).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val probe = ProbeRenderer(mpv, 64, 48)
        mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
        val pixel = withTimeoutOrNull(30_000) { probe.centrePixel.first { it != null } }
            ?: fail("no frame reached the probe")
        // The colour bytes, not the whole pixel: an opaque black frame is 0xff000000, which is not 0.
        assertTrue(pixel and 0xffffff != 0, "centre pixel is black: ${"%08x".format(pixel)}")
        probe.close(); mpv.close()
    }

    /** The GPU path draws into window buffers with the origin at the bottom left, so mpv flips, and the top stays at the top. */
    @Test
    fun theTopOfThePictureIsAtTheTop(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val picture = File(context.cacheDir, "red-over-blue.png").apply {
            val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply {
                drawRect(0f, 0f, 64f, 24f, Paint().apply { color = Color.RED })
                drawRect(0f, 24f, 64f, 48f, Paint().apply { color = Color.BLUE })
            }
            outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.Yes).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val probe = ProbeRenderer(mpv, 64, 48)
        try {
            mpv.command(MpvCommands.loadFile(picture.absolutePath)).getOrThrow()
            val (top, bottom) = withTimeoutOrNull(30_000) { probe.topAndBottom.first { it != null } }
                ?: fail("no frame reached the probe")
            assertTrue(isRed(top), "the top quarter is ${"%08x".format(top)}, not red")
            assertTrue(isBlue(bottom), "the bottom quarter is ${"%08x".format(bottom)}, not blue")
        } finally {
            probe.close()
            mpv.close()
        }
    }

    /** A resize while paused draws the current frame again at the new size, although mpv sends no new frame. */
    @Test
    fun aResizeWhilePausedRendersTheCurrentFrame(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.Yes).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val renderer = MpvRenderer(mpv)
        try {
            renderer.requestSize(320, 240)
            mpv[MpvProperties.Pause] = true
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            withTimeoutOrNull(30_000) { renderer.stats.first { it.framesRendered > 0 } } ?: fail("no first frame")
            renderer.requestSize(160, 120)
            // The stats show the new size only once a frame of that size is drawn.
            val stats = withTimeoutOrNull(10_000) { renderer.stats.first { it.width == 160 } }
                ?: fail("the resize drew nothing while paused")
            assertEquals(120, stats.height)
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** The limit makes the buffers smaller than the canvas, also while paused, and works before and after a size. */
    @Test
    fun aPixelLimitMakesTheFramesSmaller(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.Yes).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val renderer = MpvRenderer(mpv)
        suspend fun awaitSize(width: Int, height: Int) {
            withTimeoutOrNull(30_000) { renderer.stats.first { it.width == width && it.height == height } }
                ?: fail("no frame of ${width}x$height, stats ${renderer.stats.value}")
        }
        try {
            renderer.maxFramePixels = 160 * 120
            renderer.requestSize(640, 480)
            mpv[MpvProperties.Pause] = true
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            awaitSize(160, 120)
            renderer.maxFramePixels = 320 * 240
            awaitSize(320, 240)
            renderer.maxFramePixels = Int.MAX_VALUE
            awaitSize(640, 480)
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** With no size yet, every new frame is still handed back to mpv, so mpv never waits on the render call. */
    @Test
    fun framesBeforeTheFirstSizeDoNotStallMpv(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.No).applyTo(mpv)
        mpv.initialize().getOrThrow()
        mpv.requestLogMessages(MpvLogLevel.Verbose).getOrThrow()
        val renderer = MpvRenderer(mpv)
        try {
            var stall: String? = null
            val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                stall = mpv.logs.first { "not being called or stuck" in it.text }.text
            }
            val ended = async(start = CoroutineStart.UNDISPATCHED) { mpv.events.first { it is MpvEvent.EndFile } }
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            withTimeoutOrNull(30_000) { ended.await() } ?: fail("the file never ended")
            watcher.cancel()
            assertNull(stall, "mpv waited on the render call while the canvas had no size")
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** A size of 0 in either direction keeps the last size, so mpv never waits on the render call (#92). */
    @Test
    fun aZeroSizeDuringPlaybackDoesNotStallMpv(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, extra = mapOf("loop-file" to "inf")).applyTo(mpv)
        mpv.initialize().getOrThrow()
        mpv.requestLogMessages(MpvLogLevel.Verbose).getOrThrow()
        val renderer = MpvRenderer(mpv)
        try {
            var stall: String? = null
            val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                stall = mpv.logs.first { "not being called or stuck" in it.text }.text
            }
            renderer.requestSize(320, 240)
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            withTimeoutOrNull(30_000) { renderer.stats.first { it.framesRendered >= VIDEO_FRAMES } } ?: fail("no video")
            for ((w, h) in listOf(320 to 0, 0 to 240, 0 to 0, -1 to -1)) {
                renderer.requestSize(w, h)
                delay(300)
            }
            val before = renderer.stats.value.framesRendered
            renderer.requestSize(320, 240)
            withTimeoutOrNull(30_000) { renderer.stats.first { it.framesRendered >= before + VIDEO_FRAMES } } ?: fail("frames did not resume")
            assertEquals(320, renderer.stats.value.width)
            watcher.cancel()
            assertNull(stall, "mpv waited on the render call")
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** Off screen, new frames are skipped and none rendered, and mpv never waits on the render call (#131). */
    @Test
    fun anOffScreenCanvasSkipsFramesWithoutStallingMpv(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.No).applyTo(mpv)
        mpv.initialize().getOrThrow()
        mpv.requestLogMessages(MpvLogLevel.Verbose).getOrThrow()
        val renderer = MpvRenderer(mpv)
        try {
            renderer.requestSize(320, 240)
            renderer.setVisible(false)
            var stall: String? = null
            val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                stall = mpv.logs.first { "not being called or stuck" in it.text }.text
            }
            val ended = async(start = CoroutineStart.UNDISPATCHED) { mpv.events.first { it is MpvEvent.EndFile } }
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            withTimeoutOrNull(30_000) { ended.await() } ?: fail("the file never ended")
            watcher.cancel()
            assertNull(stall, "mpv waited on the render call while the canvas was off screen")
            val stats = renderer.stats.value
            // The first size can draw one frame before the canvas leaves the screen.
            assertTrue(stats.framesRendered <= 1, "rendered ${stats.framesRendered} frames off screen")
            assertTrue(stats.framesSkipped >= VIDEO_FRAMES - 1, "skipped only ${stats.framesSkipped} frames")
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    @Test
    fun aClosedCoreIsRefused() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null").applyTo(mpv)
        mpv.initialize().getOrThrow()
        mpv.close()
        assertFailsWith<IllegalStateException> { MpvRenderer(mpv) }
    }

    /** A buffer that cannot be allocated stops the renderer and says so in its stats; the app keeps running. */
    @Test
    fun aFailedResizeStopsTheRendererNotTheApp(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null").applyTo(mpv)
        mpv.initialize().getOrThrow()
        val renderer = MpvRenderer(mpv)
        try {
            renderer.requestSize(1_000_000, 1_000_000)
            val stopped = withTimeoutOrNull(10_000) { renderer.stats.first { it.failure != null } }
                ?: fail("the renderer neither drew nor reported a failure")
            assertNotNull(stopped.failure)
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** A failure during playback stops the renderer the way close() does: the core keeps its video track (#93). */
    @Test
    fun aFailureDuringPlaybackKeepsTheVideoTrackForTheNextRenderer(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, extra = mapOf("loop-file" to "inf")).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val first = MpvRenderer(mpv)
        try {
            first.requestSize(320, 240)
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            withTimeoutOrNull(30_000) { first.stats.first { it.framesRendered >= VIDEO_FRAMES } } ?: fail("the first renderer drew no video")
            first.requestSize(1_000_000, 1_000_000)
            withTimeoutOrNull(10_000) { first.stats.first { it.failure != null } } ?: fail("the renderer reported no failure")
            first.close()
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "the failure dropped the video track")
            val second = MpvRenderer(mpv)
            try {
                second.requestSize(320, 240)
                withTimeoutOrNull(30_000) { second.stats.first { it.framesRendered >= VIDEO_FRAMES } } ?: fail("the next renderer drew no video")
            } finally {
                second.close()
            }
        } finally {
            first.close()
            mpv.close()
        }
    }

    /** A renderer closed during playback leaves the video track, so a new renderer on the same core draws again. */
    @Test
    fun aNewRendererOnTheSameCoreStillGetsVideo(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, extra = mapOf("loop-file" to "inf")).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val first = MpvRenderer(mpv)
        try {
            first.requestSize(320, 240)
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            // The resize redraws the empty picture and counts as one frame, so only several frames prove the video plays.
            withTimeoutOrNull(30_000) { first.stats.first { it.framesRendered >= VIDEO_FRAMES } } ?: fail("the first renderer drew no video")
            first.close()
            assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the renderer dropped the video track")
            val second = MpvRenderer(mpv)
            try {
                second.requestSize(320, 240)
                withTimeoutOrNull(30_000) { second.stats.first { it.framesRendered >= VIDEO_FRAMES } } ?: fail("the second renderer drew no video")
            } finally {
                second.close()
            }
        } finally {
            first.close()
            mpv.close()
        }
    }

    /** When the GPU path cannot start, the renderer draws pixel frames of the software renderer instead. */
    @OptIn(ExperimentalKiteCanvasApi::class)
    @Test
    fun aGpuThatCannotStartFallsBackToPixelFrames(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.Yes).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val renderer = MpvRenderer(mpv) { throw MpvRendererException("the test refuses the GPU path") }
        try {
            assertTrue(renderer.stats.value.readback, "the fallback passes every frame through CPU memory")
            assertEquals("libmpv", mpv.getString("vo"))
            renderer.requestSize(320, 240)
            mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
            // A frame before the video is ready can be black, so wait for a coloured centre.
            val centre = withTimeoutOrNull(30_000) {
                var coloured: Int? = null
                while (coloured == null) {
                    renderer.stats.value.failure?.let { fail("the fallback stopped: $it") }
                    coloured = (renderer.frames as PixelFrames).image.withFrame { frame, _ ->
                        frame.asAndroidBitmap().getPixel(frame.width / 2, frame.height / 2)
                    }?.takeIf { it and 0xffffff != 0 }
                    if (coloured == null) delay(20)
                }
                coloured
            } ?: fail("no coloured pixel frame, stats ${renderer.stats.value}")
            assertTrue(centre and 0xffffff != 0)
            assertTrue(renderer.stats.value.framesRendered > 0)
        } finally {
            renderer.close()
            mpv.close()
        }
    }

    /** A core that closes on an interrupted thread still frees the GPU context first and ends its render thread (#80). */
    @Test
    fun anInterruptedCloseEndsTheGpuRenderer(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mpv = Mpv.create(context)
        MpvOptions.forCanvas().copy(ao = "null", hwdec = HwdecMode.No, keepOpen = KeepOpenMode.Yes).applyTo(mpv)
        mpv.initialize().getOrThrow()
        val before = Thread.getAllStackTraces().keys.filter { it.name == "mpv-kmp-render" }.toSet()
        val renderer = MpvRenderer(mpv)
        assertTrue(!renderer.stats.value.readback || android.os.Build.VERSION.SDK_INT < 31, "this test needs the GPU path")
        renderer.requestSize(320, 240)
        mpv.command(MpvCommands.loadFile(TestVideo.writeTo(context.cacheDir).absolutePath)).getOrThrow()
        withTimeoutOrNull(30_000) { while (renderer.stats.value.framesRendered == 0L) delay(20) }
            ?: fail("no frame before the close")
        val ours = Thread.getAllStackTraces().keys.filter { it.name == "mpv-kmp-render" && it.isAlive }.toSet() - before
        assertEquals(1, ours.size, "the GPU renderer runs one render thread")
        var failure: Throwable? = null
        var interruptKept = false
        val closer = Thread {
            Thread.currentThread().interrupt()
            try {
                mpv.close()
            } catch (t: Throwable) {
                failure = t
            }
            interruptKept = Thread.interrupted()
        }
        closer.start()
        closer.join(30_000)
        assertTrue(!closer.isAlive, "close never returned")
        assertNull(failure, "close failed")
        assertTrue(interruptKept, "close cleared the interrupt of its caller")
        ours.forEach { it.join(10_000) }
        assertTrue(ours.none { it.isAlive }, "the render thread still runs after the core closed")
    }

    private fun isRed(argb: Int) = (argb shr 16 and 0xff) > 200 && (argb and 0xff) < 60
    private fun isBlue(argb: Int) = (argb and 0xff) > 200 && (argb shr 16 and 0xff) < 60

    private companion object { const val VIDEO_FRAMES = 5 }
}
