package com.example.flash_qam

import com.example.flash_qam.model.FovResult
import com.example.flash_qam.model.OrientationData
import com.example.flash_qam.optics.GrpProjectionCalculator
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class GrpProjectionCalculatorTest {

    @Test
    fun testGrpFormattingHeaderAndStructure() {
        val cal = Calendar.getInstance().apply {
            set(2025, Calendar.FEBRUARY, 20, 16, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val timestampMs = cal.timeInMillis

        val orientation = OrientationData(pitch = 15.0, roll = 0.0)
        val fovResult = FovResult(
            fovHDegrees = 60.0,
            fovVDegrees = 40.0,
            effectiveFocalLengthMm = 4.0f,
            focalLength35mmEquivalentMm = 24.0f
        )

        val (fileName, content) = GrpProjectionCalculator.calculateAndFormatGrp(
            timestampMs = timestampMs,
            orientation = orientation,
            fovResult = fovResult,
            waterDistanceMeters = 10.0f
        )

        assertTrue(fileName.endsWith("-GRP.dat"))

        val lines = content.trim().split("\n")
        assertTrue(lines.size >= 7)
        assertTrue(lines[0] == "GRP")
        assertTrue(lines[1] == "4")
        assertTrue(lines[2] == "x\ty\tz\ti\tj")

        // Verify z column is -999.00 on all 4 point lines
        for (idx in 3..6) {
            val tokens = lines[idx].split("\t")
            assertTrue(tokens.size == 5)
            assertTrue(tokens[2] == "-999.00")
        }
    }
}
