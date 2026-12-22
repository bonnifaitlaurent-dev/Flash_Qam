package com.example.flash_qam

import com.example.flash_qam.model.FovResult
import com.example.flash_qam.model.OrientationData
import com.example.flash_qam.optics.FileNamer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FileNamerTest {

    @Test
    fun testFileNameGenerationWithValidData() {
        val cal = Calendar.getInstance().apply {
            set(2025, Calendar.FEBRUARY, 20, 16, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val timestampMs = cal.timeInMillis
        val expectedDateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))

        val fileName = FileNamer.generateFileName(timestampMs)

        assertEquals("${expectedDateStr}-VID.mp4", fileName)
    }

    @Test
    fun testMetadataFileContentGeneration() {
        val cal = Calendar.getInstance().apply {
            set(2025, Calendar.FEBRUARY, 20, 16, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val timestampMs = cal.timeInMillis
        val expectedDateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))

        val orientation = OrientationData(pitch = 12.3, roll = -4.2)
        val fovResult = FovResult(
            fovHDegrees = 64.2,
            fovVDegrees = 38.8,
            effectiveFocalLengthMm = 4.0f,
            focalLength35mmEquivalentMm = 24.0f
        )

        val mdFileName = FileNamer.generateMetadataFileName(timestampMs)
        val mdContent = FileNamer.generateMetadataContent(
            timestampMs = timestampMs,
            orientation = orientation,
            fovResult = fovResult,
            waterDistanceMeters = 1.85f,
            waterHeightMeters = 2.40f,
            comment = "Test"
        )

        assertEquals("${expectedDateStr}-MD.txt", mdFileName)
        assertTrue(mdContent.contains("[GENERAL]"))
        assertTrue(mdContent.contains("Fichier_Video=${expectedDateStr}-VID.mp4"))
        assertTrue(mdContent.contains("Fichier_GRP=${expectedDateStr}-GRP.dat"))
        assertTrue(mdContent.contains("Pitch_deg=12.3"))
        assertTrue(mdContent.contains("Roll_deg=-4.2"))
        assertTrue(mdContent.contains("Angle_d_ouverture_horizontal_deg=64.2"))
        assertTrue(mdContent.contains("Angle_d_ouverture_vertical_deg=38.8"))
        assertTrue(mdContent.contains("Distance_Capteur_Eau_m=1.85"))
        assertTrue(mdContent.contains("Hauteur_d_eau_m=2.40"))
        assertTrue(mdContent.contains("Texte_libre=Test"))
    }
}
