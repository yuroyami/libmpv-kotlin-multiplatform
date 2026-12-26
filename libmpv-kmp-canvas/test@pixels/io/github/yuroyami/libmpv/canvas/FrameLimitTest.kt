package io.github.yuroyami.libmpv.canvas

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FrameLimitTest {
    @Test
    fun aFrameWithinTheLimitKeepsItsSize() {
        assertEquals(IntSize(1920, 1080), limitFrame(1920, 1080, Int.MAX_VALUE))
        assertEquals(IntSize(1280, 720), limitFrame(1280, 720, 1280 * 720))
    }

    @Test
    fun aLargerFrameKeepsItsShape() {
        assertEquals(IntSize(1280, 720), limitFrame(3840, 2160, 1280 * 720))
        assertEquals(IntSize(720, 1280), limitFrame(2160, 3840, 1280 * 720))
    }

    @Test
    fun noShapePassesTheLimitOrLosesASide() {
        for (width in listOf(1, 7, 1080, 100_000, Int.MAX_VALUE)) for (height in listOf(1, 3, 1919, Int.MAX_VALUE)) {
            for (limit in listOf(1, 10, 921_600)) {
                val size = limitFrame(width, height, limit)
                assertTrue(size.width in 1..width && size.height in 1..height, "$width x $height at $limit gave $size")
                assertTrue(size.width.toLong() * size.height <= limit, "$width x $height at $limit gave $size")
            }
        }
    }

    @Test
    fun aLimitOfZeroIsRefused() {
        assertFailsWith<IllegalArgumentException> { checkMaxFramePixels(0) }
    }
}
