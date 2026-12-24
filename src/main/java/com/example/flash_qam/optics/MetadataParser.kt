package com.example.flash_qam.optics

import com.example.flash_qam.model.AcquisitionMetadata

object MetadataParser {

    fun parse(content: String, mdFileName: String): AcquisitionMetadata? {
        if (content.isBlank()) return null

        val map = mutableMapOf<String, String>()
        var currentCommentBuilder: StringBuilder? = null

        val lines = content.lines()
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                if (trimmed == "[COMMENTAIRES]") {
                    currentCommentBuilder = StringBuilder()
                }
                continue
            }

            if (currentCommentBuilder != null) {
                if (currentCommentBuilder.isEmpty()) {
                    if (trimmed.startsWith("Texte_libre=")) {
                        currentCommentBuilder.append(trimmed.substringAfter("Texte_libre="))
                    }
                } else {
                    currentCommentBuilder.append("\n").append(line)
                }
                continue
            }

            if (trimmed.contains("=")) {
                val key = trimmed.substringBefore("=").trim()
                val value = trimmed.substringAfter("=").trim()
                map[key] = value
            }
        }

        val commentText = currentCommentBuilder?.toString()?.trim()
            ?: map["Texte_libre"]
            ?: "Aucun"

        // Extract baseName & versionSuffix from mdFileName (e.g., "20260330_143000_v2-MD.txt" or "20260330_143000-MD.txt")
        val cleanName = mdFileName.substringBefore("-MD")
        val versionRegex = Regex("(.*?)(_v\\d+)?$")
        val match = versionRegex.matchEntire(cleanName)
        val baseName = match?.groupValues?.get(1) ?: cleanName
        val versionSuffix = match?.groupValues?.get(2) ?: ""

        val timestampStr = map["Horodatage"] ?: baseName
        val videoFileName = map["Fichier_Video"] ?: "${baseName}-VID.mp4"
        val grpFileName = map["Fichier_GRP"] ?: "${cleanName}-GRP.dat"

        val pitchDeg = map["Pitch_deg"]?.toDoubleOrNull()
        val rollDeg = map["Roll_deg"]?.toDoubleOrNull()
        val fovH = map["Angle_d_ouverture_horizontal_deg"]?.toDoubleOrNull()
        val fovV = map["Angle_d_ouverture_vertical_deg"]?.toDoubleOrNull()

        val waterDistance = map["Distance_Capteur_Eau_m"]?.replace(',', '.')?.toFloatOrNull() ?: 2.0f
        val waterHeight = map["Hauteur_d_eau_m"]?.replace(',', '.')?.toFloatOrNull() ?: -999.0f

        return AcquisitionMetadata(
            baseName = baseName,
            versionSuffix = versionSuffix,
            mdFileName = mdFileName,
            timestampStr = timestampStr,
            videoFileName = videoFileName,
            grpFileName = grpFileName,
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            fovHDegrees = fovH,
            fovVDegrees = fovV,
            waterDistanceMeters = waterDistance,
            waterHeightMeters = waterHeight,
            comment = commentText
        )
    }
}
