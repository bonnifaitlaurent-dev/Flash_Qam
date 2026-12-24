package com.example.flash_qam.optics

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.tan

object A4Detector {

    const val A4_WIDTH_MM = 297.0f   // Landscape A4 real width in mm

    /**
     * Crops a bitmap to match the physical display screen aspect ratio (FILL_CENTER / Full Screen).
     */
    fun cropToDisplayRatio(bitmap: Bitmap, displayWidth: Float, displayHeight: Float): Bitmap {
        if (displayWidth <= 0f || displayHeight <= 0f) return bitmap

        val bitmapW = bitmap.width.toFloat()
        val bitmapH = bitmap.height.toFloat()

        val bitmapAspect = bitmapW / bitmapH
        val displayAspect = displayWidth / displayHeight

        return try {
            if (displayAspect > bitmapAspect) {
                // Screen is wider than bitmap (crop top/bottom)
                val newH = (bitmapW / displayAspect).toInt().coerceIn(1, bitmap.height)
                val topY = ((bitmap.height - newH) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(bitmap, 0, topY, bitmap.width, newH)
            } else if (displayAspect < bitmapAspect) {
                // Screen is taller than bitmap (crop left/right)
                val newW = (bitmapH * displayAspect).toInt().coerceIn(1, bitmap.width)
                val leftX = ((bitmap.width - newW) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(bitmap, leftX, 0, newW, bitmap.height)
            } else {
                bitmap
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    /**
     * Detects left and right vertical edge X coordinates (xLeft, xRight) of the white A4 paper.
     * Uses Sobel Gradient Line Edge Detection across full 1% .. 99% width span.
     */
    fun detectA4Edges(bitmap: Bitmap): Pair<Float, Float> {
        val w = bitmap.width.toFloat()
        val defaultLeft = w * 0.25f
        val defaultRight = w * 0.75f
        val fallback = Pair(defaultLeft, defaultRight)

        try {
            // Ensure software ARGB_8888 bitmap so getPixel() is allowed
            val srcBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
            } else {
                bitmap
            }

            val scale = 0.25f
            val sampleW = (srcBitmap.width * scale).toInt()
            val sampleH = (srcBitmap.height * scale).toInt()
            if (sampleW <= 10 || sampleH <= 10) return fallback

            val scaledBitmap = Bitmap.createScaledBitmap(srcBitmap, sampleW, sampleH, false)
            val invScale = 1f / scale

            val pixels = IntArray(sampleW * sampleH)
            scaledBitmap.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)

            // Compute Sobel Vertical Edge Profile G_x(x) across central rows (20% .. 80%)
            val startY = (sampleH * 0.20).toInt()
            val endY = (sampleH * 0.80).toInt()
            val numRows = (endY - startY).coerceAtLeast(1)

            val edgeProfile = FloatArray(sampleW)

            for (x in 2 until sampleW - 2) {
                var gradSum = 0f
                for (y in startY until endY) {
                    val rowOffset = y * sampleW
                    val pLeft = pixels[rowOffset + (x - 2)]
                    val pRight = pixels[rowOffset + (x + 2)]

                    val lumLeft = 0.299f * Color.red(pLeft) + 0.587f * Color.green(pLeft) + 0.114f * Color.blue(pLeft)
                    val lumRight = 0.299f * Color.red(pRight) + 0.587f * Color.green(pRight) + 0.114f * Color.blue(pRight)

                    gradSum += abs(lumRight - lumLeft)
                }
                edgeProfile[x] = gradSum / numRows
            }

            // Search Left Edge Peak in region [1% .. 49% of width]
            var maxLeftGrad = 0f
            var bestLeftX = -1
            val leftEnd = (sampleW * 0.49).toInt()

            for (x in 1 until leftEnd) {
                if (edgeProfile[x] > maxLeftGrad) {
                    maxLeftGrad = edgeProfile[x]
                    bestLeftX = x
                }
            }

            // Search Right Edge Peak in region [51% .. 99% of width]
            var maxRightGrad = 0f
            var bestRightX = -1
            val rightStart = (sampleW * 0.51).toInt()

            for (x in rightStart until (sampleW - 1)) {
                if (edgeProfile[x] > maxRightGrad) {
                    maxRightGrad = edgeProfile[x]
                    bestRightX = x
                }
            }

            if (bestLeftX != -1 && bestRightX != -1 && (bestRightX - bestLeftX) > sampleW * 0.10 && maxLeftGrad > 4f && maxRightGrad > 4f) {
                return Pair(bestLeftX * invScale, bestRightX * invScale)
            }
        } catch (_: Exception) {
            // Return fallback on error
        }

        return fallback
    }

    /**
     * Trigonometric calculation of calibrated FOV_H and FOV_V based on A4 width in pixels (xRight - xLeft).
     * FOV_V is deduced from the video frame aspect ratio (H_frame / W_frame).
     */
    fun calculateCalibratedFovFromWidth(
        a4WidthPx: Float,
        frameWidthPx: Int,
        frameHeightPx: Int,
        distanceCm: Float
    ): Pair<Double, Double> {
        if (a4WidthPx <= 0f || distanceCm <= 0f || frameWidthPx <= 0 || frameHeightPx <= 0) {
            return Pair(0.0, 0.0)
        }

        val dMm = (distanceCm * 10.0f).toDouble()
        val wMm = A4_WIDTH_MM.toDouble()

        // Horizontal FOV calculation (along length of smartphone)
        val hFovRad = 2.0 * atan((frameWidthPx.toDouble() / a4WidthPx.toDouble()) * (wMm / (2.0 * dMm)))
        val hFovDeg = Math.toDegrees(hFovRad)

        // Vertical FOV deduction from video frame aspect ratio
        val tanHalfV = (frameHeightPx.toDouble() / frameWidthPx.toDouble()) * tan(hFovRad / 2.0)
        val vFovRad = 2.0 * atan(tanHalfV)
        val vFovDeg = Math.toDegrees(vFovRad)

        return Pair(hFovDeg, vFovDeg)
    }
}
