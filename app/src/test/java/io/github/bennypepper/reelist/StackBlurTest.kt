package io.github.bennypepper.reelist

import io.github.bennypepper.reelist.ui.StackBlur
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StackBlurTest {

    @Test
    fun blurPixels_preservesUniformColorExactly() {
        val width = 8
        val height = 6
        val color = 0xCC336699.toInt()
        val pixels = IntArray(width * height) { color }

        StackBlur.blurPixels(pixels, width, height, radius = 3)

        assertTrue(pixels.all { it == color })
    }

    @Test
    fun blurPixels_smoothsSharpContrastSymmetrically() {
        val width = 9
        val height = 9
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val pixels = IntArray(width * height) { black }
        pixels[4 * width + 4] = white

        StackBlur.blurPixels(pixels, width, height, radius = 2)

        val centerRed = (pixels[4 * width + 4] ushr 16) and 0xFF
        val neighborRightRed = (pixels[4 * width + 5] ushr 16) and 0xFF
        val neighborLeftRed = (pixels[4 * width + 3] ushr 16) and 0xFF
        val neighborUpRed = (pixels[3 * width + 4] ushr 16) and 0xFF
        val neighborDownRed = (pixels[5 * width + 4] ushr 16) and 0xFF

        assertTrue("Center peak should soften below 255", centerRed in 1 until 255)
        assertTrue("Energy should spread to neighbors", neighborRightRed > 0)
        assertEquals(neighborLeftRed, neighborRightRed)
        assertEquals(neighborUpRed, neighborDownRed)
        assertEquals(0xFF, (pixels[4 * width + 4] ushr 24) and 0xFF)
    }

    @Test
    fun blurPixels_handlesZeroAndSmallDimensionsSafely() {
        val single = intArrayOf(0xFF123456.toInt())
        StackBlur.blurPixels(single, width = 1, height = 1, radius = 5)
        assertEquals(0xFF123456.toInt(), single[0])

        val original = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        val copy = original.copyOf()
        StackBlur.blurPixels(copy, width = 2, height = 1, radius = 0)
        assertEquals(original.toList(), copy.toList())

        StackBlur.blurPixels(copy, width = 0, height = 1, radius = 2)
        assertEquals(original.toList(), copy.toList())

        StackBlur.blurPixels(copy, width = 2, height = 1, radius = 2, scratch = IntArray(1))
        assertEquals(original.toList(), copy.toList())
    }
}
