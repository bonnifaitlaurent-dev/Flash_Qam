package com.example.flash_qam

import com.example.flash_qam.model.CameraOpticsParams
import com.example.flash_qam.optics.FovCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FovCalculatorTest {

    @Test
    fun testFovCalculationWithStandardParams() {
        val params = CameraOpticsParams(
            physicalSensorWidthMm = 5.76f,
            physicalSensorHeightMm = 4.29f,
            activeArrayWidthPx = 4032,
            activeArrayHeightPx = 3024,
            physicalFocalLengthMm = 4.0f,
            cropRegionWidthPx = 4032,
            cropRegionHeightPx = 2268,
            zoomRatio = 1.0f
        )

        val result = FovCalculator.calculateFov(params)

        assertTrue(result.fovHDegrees > 60.0 && result.fovHDegrees < 80.0)
        assertTrue(result.fovVDegrees > 40.0 && result.fovVDegrees < 60.0)
        assertEquals(4.0f, result.effectiveFocalLengthMm, 0.01f)
    }
}
