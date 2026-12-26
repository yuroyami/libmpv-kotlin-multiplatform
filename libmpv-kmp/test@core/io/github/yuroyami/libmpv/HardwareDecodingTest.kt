package io.github.yuroyami.libmpv

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** The copy mode of the system's hardware decoder with H.264. A machine without a decoder plays the clip on the CPU. */
class HardwareDecodingTest {
    /** 25 frames of [ColourClip.ARGB], 320 by 240, H.264 in Matroska. */
    private val clip = "GkXfo6NChoEBQveBAULygQRC84EIQoKIbWF0cm9za2FCh4EEQoWBAhhTgGcBAAAAAAAEvRFNm3TAv4TILRyiTbuLU6uEFUmpZlOsgaFNu4tTq4QWVK5rU6yB8U27jFOrhBJUw2dTrIIBik27jFOrhBxTu2tTrIIEoewBAAAAAAAAUwAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAFUmpZsu/hFzKslcq17GDD0JATYCNTGF2ZjYzLjE2LjEwMFdBjUxhdmY2My4xNi4xMDBzpJDoQ7qPZHqoek7aeES0hE/6RImIQI9AAAAAAAAWVK5rQJO/hIKtEW6uAQAAAAAAAITXgQFzxYgukWz/zyIBnpyBACK1nIN1bmSIgQCGj1ZfTVBFRzQvSVNPL0FWQ4OBASPjg4QCYloA4JGwggFAuoHwmoECVbCEVbmBAVXugQDsAQAAAAAAAAIAAGOiqAFNQA3/4QAYZ01ADdkBQfsBEAAAAwAQAAADAyDxQqSAAQAFaOvBssgSVMNnQIO/hPyK465zc6BjwIBnyJpFo4dFTkNPREVSRIeNTGF2ZjYzLjE2LjEwMHNz12PAi2PFiC6RbP/PIgGeZ8iiRaOHRU5DT0RFUkSHlUxhdmM2My4yNC4xMDAgbGlieDI2NGfIoUWjiERVUkFUSU9ORIeTMDA6MDA6MDEuMDAwMDAwMDAwAB9DtnVCiL+EYRKgDueBAKPDgQAAgAAAADtliIQ//r1n5lhXQdKH55Z3IYbwlf9LpMIxSfdZO21WAABOeObQmmjQjgzgHGAABURXwMrgspBAQL0rqaORgQAoAAAAAAlBmjsf5EAAC7ijlYEAUAAAAAANQZpPCGTKYf/kQAALuaOWgQB4AAAAAA5BmnJ4Q8mUwP/kQAALuKOWgQCgAAAAAA5BmpJ4Q8mUwP/kQAALuaOWgQDIAAAAAA5BmrJ4Q8mUwP/kQAALuaOWgQDwAAAAAA5BmtJ4Q8mUwP/kQAALuaOWgQEYAAAAAA5BmvJ4Q8mUwP/kQAALuaOWgQFAAAAAAA5BmxJ4Q8mUwP/kQAALuKOWgQFoAAAAAA5BmzJ4Q8mUwP/kQAALuKOWgQGQAAAAAA5Bm1J4Q8mUwP/kQAALuaOWgQG4AAAAAA5Bm3J4Q8mUwP/kQAALuKOWgQHgAAAAAA5Bm5J4Q8mUwP/kQAALuKOWgQIIAAAAAA5Bm7J4Q8mUwP/kQAALuaOWgQIwAAAAAA5Bm9J4Q8mUwP/kQAALuaOWgQJYAAAAAA5Bm/J4Q8mUwP/kQAALuaOWgQKAAAAAAA5BmhJ4Q8mUwP/kQAALuKOWgQKoAAAAAA5BmjJ4Q8mUwP/kQAALuKOWgQLQAAAAAA5BmlJ4Q8mUwP/kQAALuaOWgQL4AAAAAA5BmnJ4Q8mUwP/kQAALuKOWgQMgAAAAAA5BmpJ4Q8mUwP/kQAALuKOWgQNIAAAAAA5BmrJ4Q8mUwP/kQAALuaOWgQNwAAAAAA5BmtJ4Q8mUwP/kQAALuKOWgQOYAAAAAA5BmvJ4Q8mUwP/kQAALuaOWgQPAAAAAAA5BmxJ4Q8mUwP/kQAALuRxTu2uXv4RSKZw9u4+zgQC3iveBAfGCAhPwgQk="

    /** The hardware decoder that decoded the clip, or "no". Fails when the clip does not show in the right colour. */
    private fun play(hwdec: String): String {
        val mpv = createTestCore()
        try {
            mpv.setOption("ao", "null").getOrThrow()
            mpv.setOption("hwdec", hwdec).getOrThrow()
            mpv.setOption("loop-file", "inf").getOrThrow()
            mpv.initialize().getOrThrow()
            MpvRenderContext.createSoftware(mpv).use { context ->
                mpv.command(MpvCommand.of("loadfile", writeTestFile("h264-$hwdec.mkv", Base64.decode(clip)))).getOrThrow()
                val target = PixelBuffer.ofInts(IntArray(320 * 240), 320, 240, AlphaKind.Opaque)
                val start = TimeSource.Monotonic.markNow()
                var colour = 0
                while (!ColourClip.near(ColourClip.ARGB, colour)) {
                    assertTrue(start.elapsedNow().inWholeSeconds < 20, "hwdec=$hwdec: the last centre pixel was ${colour.toUInt().toString(16)}")
                    if (!context.waitForFrame(timeoutMillis = 100)) continue
                    colour = context.render(target).getOrThrow().argbAt(160, 120)
                    context.reportSwap()
                }
                return assertNotNull(mpv.getString("hwdec-current"), "hwdec-current is unavailable while the clip plays")
            }
        } finally {
            mpv.close()
        }
    }

    @Test
    fun theClipPlaysWithTheCopyModeOfTheSystem() {
        assertEquals("no", play("no"))
        for (mode in listOf("videotoolbox-copy", "d3d11va-copy")) {
            val current = play(mode)
            assertTrue(current == mode || current == "no", "hwdec=$mode gave $current")
            println(if (current == mode) "$mode decodes here" else "$mode is not here, the CPU decoded")
        }
    }
}
