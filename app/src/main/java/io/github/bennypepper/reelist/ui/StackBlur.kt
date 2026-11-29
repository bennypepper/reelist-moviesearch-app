package io.github.bennypepper.reelist.ui

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin, zero-dependency, allocation-friendly O(N) fast separable StackBlur / 3-pass
 * Gaussian-approximation blur for real-time Android 7-11 (API 24-30) live backdrop glassmorphism.
 */
object StackBlur {

    private const val PASS_COUNT = 3
    private const val MAX_RADIUS = 64

    /**
     * Blurs [bitmap] in place using a 3-pass separable box blur (cubic B-spline Gaussian
     * approximation). Supply reusable [pixels] and [scratch] arrays of length
     * `bitmap.width * bitmap.height` for zero per-frame allocations.
     */
    fun blurBitmap(
        bitmap: Bitmap,
        radius: Int,
        pixels: IntArray? = null,
        scratch: IntArray? = null
    ) {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0 || radius <= 0) return

        val size = width * height
        val buf = if (pixels != null && pixels.size >= size) pixels else IntArray(size)
        val tmp = if (scratch != null && scratch.size >= size) scratch else IntArray(size)

        bitmap.getPixels(buf, 0, width, 0, 0, width, height)
        blurPixels(buf, width, height, radius, tmp)
        bitmap.setPixels(buf, 0, width, 0, 0, width, height)
    }

    /**
     * Blurs an ARGB_8888 [pixels] array in place in O(width * height) time independent of [radius].
     * Pure Kotlin with zero Android framework calls so it is directly unit-testable on JVM.
     */
    fun blurPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        scratch: IntArray = IntArray(width * height)
    ) {
        if (width <= 0 || height <= 0 || radius <= 0) return
        val size = width * height
        if (pixels.size < size || scratch.size < size) return

        val r = radius.coerceIn(1, MAX_RADIUS)
        repeat(PASS_COUNT) {
            boxBlurHorizontal(pixels, scratch, width, height, r)
            boxBlurVertical(scratch, pixels, width, height, r)
        }
    }

    private fun boxBlurHorizontal(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val window = radius * 2 + 1
        val halfWindow = window / 2
        val lastX = width - 1

        for (y in 0 until height) {
            val row = y * width
            val firstPixel = src[row]
            val edgeCount = radius + 1

            var sumA = ((firstPixel ushr 24) and 0xFF) * edgeCount
            var sumR = ((firstPixel ushr 16) and 0xFF) * edgeCount
            var sumG = ((firstPixel ushr 8) and 0xFF) * edgeCount
            var sumB = (firstPixel and 0xFF) * edgeCount

            for (i in 1..radius) {
                val p = src[row + min(i, lastX)]
                sumA += (p ushr 24) and 0xFF
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }

            for (x in 0 until width) {
                val a = (sumA + halfWindow) / window
                val r = (sumR + halfWindow) / window
                val g = (sumG + halfWindow) / window
                val b = (sumB + halfWindow) / window
                dst[row + x] = (a shl 24) or (r shl 16) or (g shl 8) or b

                val addPixel = src[row + min(x + radius + 1, lastX)]
                val subPixel = src[row + max(x - radius, 0)]

                sumA += ((addPixel ushr 24) and 0xFF) - ((subPixel ushr 24) and 0xFF)
                sumR += ((addPixel ushr 16) and 0xFF) - ((subPixel ushr 16) and 0xFF)
                sumG += ((addPixel ushr 8) and 0xFF) - ((subPixel ushr 8) and 0xFF)
                sumB += (addPixel and 0xFF) - (subPixel and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val window = radius * 2 + 1
        val halfWindow = window / 2
        val lastY = height - 1

        for (x in 0 until width) {
            val firstPixel = src[x]
            val edgeCount = radius + 1

            var sumA = ((firstPixel ushr 24) and 0xFF) * edgeCount
            var sumR = ((firstPixel ushr 16) and 0xFF) * edgeCount
            var sumG = ((firstPixel ushr 8) and 0xFF) * edgeCount
            var sumB = (firstPixel and 0xFF) * edgeCount

            for (i in 1..radius) {
                val p = src[min(i, lastY) * width + x]
                sumA += (p ushr 24) and 0xFF
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }

            for (y in 0 until height) {
                val a = (sumA + halfWindow) / window
                val r = (sumR + halfWindow) / window
                val g = (sumG + halfWindow) / window
                val b = (sumB + halfWindow) / window
                dst[y * width + x] = (a shl 24) or (r shl 16) or (g shl 8) or b

                val addPixel = src[min(y + radius + 1, lastY) * width + x]
                val subPixel = src[max(y - radius, 0) * width + x]

                sumA += ((addPixel ushr 24) and 0xFF) - ((subPixel ushr 24) and 0xFF)
                sumR += ((addPixel ushr 16) and 0xFF) - ((subPixel ushr 16) and 0xFF)
                sumG += ((addPixel ushr 8) and 0xFF) - ((subPixel ushr 8) and 0xFF)
                sumB += (addPixel and 0xFF) - (subPixel and 0xFF)
            }
        }
    }
}
