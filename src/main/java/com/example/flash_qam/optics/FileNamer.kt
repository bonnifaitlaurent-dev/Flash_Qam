package com.example.flash_qam.optics

import com.example.flash_qam.model.FovResult
import com.example.flash_qam.model.OrientationData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FileNamer {

    fun generateFileName(timestampMs: Long): String {
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        return "${dateStr}-VID.mp4"
    }

    fun generateMetadataFileName(timestampMs: Long): String {
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        return "${dateStr}-MD.txt"
    }

    fun generateMetadataContent(
        timestampMs: Long,
        orientation: OrientationData?,
        fovResult: FovResult?,
        waterDistanceMeters: Float,
        waterHeightMeters: Float = -999.0f,
        comment: String = ""
    ): String {
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        val readableDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMs))

        val videoFileName = "${dateStr}-VID.mp4"
        val grpFileName = if (orientation != null && orientation.isAvailable) {
            "${dateStr}-GRP.dat"
        } else {
            "NA"
        }

        val pitchStr = if (orientation != null && orientation.isAvailable) {
            String.format(Locale.US, "%.1f", abs(orientation.pitch))
        } else {
            "NA"
        }

        val rollStr = if (orientation != null && orientation.isAvailable) {
            String.format(Locale.US, "%.1f", orientation.roll)
        } else {
            "NA"
        }

        val hFovStr = if (fovResult != null) {
            String.format(Locale.US, "%.1f", fovResult.fovHDegrees)
        } else {
            "NA"
        }

        val vFovStr = if (fovResult != null) {
            String.format(Locale.US, "%.1f", fovResult.fovVDegrees)
        } else {
            "NA"
        }

        val distStr = String.format(Locale.US, "%.2f", waterDistanceMeters)
        val heightStr = String.format(Locale.US, "%.2f", waterHeightMeters)
        val commentStr = if (comment.isBlank()) "Aucun" else comment.trim()

        return """
            |[GENERAL]
            |Horodatage=$readableDate
            |Fichier_Video=$videoFileName
            |Fichier_GRP=$grpFileName
            |
            |[INCLINAISON]
            |Pitch_deg=$pitchStr
            |Roll_deg=$rollStr
            |
            |[OUVERTURE_OPTIQUE]
            |Angle_d_ouverture_horizontal_deg=$hFovStr
            |Angle_d_ouverture_vertical_deg=$vFovStr
            |
            |[MESURE_TERRAIN]
            |Distance_Capteur_Eau_m=$distStr
            |Hauteur_d_eau_m=$heightStr
            |
            |[COMMENTAIRES]
            |Texte_libre=$commentStr
        """.trimMargin()
    }
}
