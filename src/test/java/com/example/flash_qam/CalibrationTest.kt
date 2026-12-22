package com.example.flash_qam

import com.example.flash_qam.optics.A4Detector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationTest {

    @Test
    fun testCalibratedFovCalculationAt150cm() {
        val frameWidthPx = 1920
        val frameHeightPx = 1080
        val a4WidthPx = 960f
        val distanceCm = 150f

        val (fovH, fovV) = A4Detector.calculateCalibratedFovFromWidth(
            a4WidthPx = a4WidthPx,
            frameWidthPx = frameWidthPx,
            frameHeightPx = frameHeightPx,
            distanceCm = distanceCm
        )

        assertTrue(fovH > 20.0 && fovH < 25.0)
        assertTrue(fovV > 10.0 && fovV < 15.0)
        assertEquals(22.4, fovH, 0.2)
        assertEquals(12.7, fovV, 0.2)
    }

    @Test
    fun testCalibratedFovCalculationWithInvalidInputs() {
        val (fovH, fovV) = A4Detector.calculateCalibratedFovFromWidth(
            a4WidthPx = 0f,
            frameWidthPx = 1920,
            frameHeightPx = 1080,
            distanceCm = 150f
        )

        assertEquals(0.0, fovH, 0.001)
        assertEquals(0.0, fovV, 0.001)
    }
}
