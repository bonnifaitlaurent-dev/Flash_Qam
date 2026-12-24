package com.example.flash_qam

import com.example.flash_qam.optics.MetadataParser
import org.junit.Assert.*
import org.junit.Test

class MetadataParserTest {

    @Test
    fun testParseMetadataSuccess() {
        val sampleMd = """
            |[GENERAL]
            |Horodatage=2026-03-30 14:30:00
            |Fichier_Video=20260330_143000-VID.mp4
            |Fichier_GRP=20260330_143000-GRP.dat
            |
            |[INCLINAISON]
            |Pitch_deg=45.0
            |Roll_deg=0.5
            |
            |[OUVERTURE_OPTIQUE]
            |Angle_d_ouverture_horizontal_deg=62.5
            |Angle_d_ouverture_vertical_deg=38.1
            |
            |[MESURE_TERRAIN]
            |Distance_Capteur_Eau_m=2.50
            |Hauteur_d_eau_m=-999.00
            |
            |[COMMENTAIRES]
            |Texte_libre=Test comment line 1
        """.trimMargin()

        val parsed = MetadataParser.parse(sampleMd, "20260330_143000-MD.txt")
        assertNotNull(parsed)
        assertEquals("20260330_143000", parsed!!.baseName)
        assertEquals("", parsed.versionSuffix)
        assertEquals("2026-03-30 14:30:00", parsed.timestampStr)
        assertEquals("20260330_143000-VID.mp4", parsed.videoFileName)
        assertEquals(45.0, parsed.pitchDeg!!, 0.001)
        assertEquals(0.5, parsed.rollDeg!!, 0.001)
        assertEquals(62.5, parsed.fovHDegrees!!, 0.001)
        assertEquals(38.1, parsed.fovVDegrees!!, 0.001)
        assertEquals(2.50f, parsed.waterDistanceMeters, 0.01f)
        assertEquals(-999.00f, parsed.waterHeightMeters, 0.01f)
        assertEquals("Test comment line 1", parsed.comment)
    }

    @Test
    fun testParseMetadataVersioned() {
        val sampleMd = """
            |[GENERAL]
            |Horodatage=2026-03-30 14:30:00
            |Fichier_Video=20260330_143000-VID.mp4
            |Fichier_GRP=20260330_143000_v2-GRP.dat
            |
            |[INCLINAISON]
            |Pitch_deg=45.0
            |Roll_deg=0.5
            |
            |[OUVERTURE_OPTIQUE]
            |Angle_d_ouverture_horizontal_deg=62.5
            |Angle_d_ouverture_vertical_deg=38.1
            |
            |[MESURE_TERRAIN]
            |Distance_Capteur_Eau_m=3.00
            |Hauteur_d_eau_m=12.50
            |
            |[COMMENTAIRES]
            |Texte_libre=Updated version comment
        """.trimMargin()

        val parsed = MetadataParser.parse(sampleMd, "20260330_143000_v2-MD.txt")
        assertNotNull(parsed)
        assertEquals("20260330_143000", parsed!!.baseName)
        assertEquals("_v2", parsed.versionSuffix)
        assertEquals("20260330_143000_v2-MD.txt", parsed.mdFileName)
        assertEquals(3.00f, parsed.waterDistanceMeters, 0.01f)
        assertEquals(12.50f, parsed.waterHeightMeters, 0.01f)
    }
}
