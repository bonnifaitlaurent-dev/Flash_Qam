package com.example.flash_qam.repository

import android.content.Context
import android.util.Log
import com.example.flash_qam.model.CalibrationData
import org.json.JSONObject
import java.io.File

class CalibrationRepository(private val context: Context) {

    companion object {
        private const val TAG = "CalibrationRepository"
        private const val FILE_NAME = "fov_calibration.json"
    }

    private val calibrationFile: File
        get() = File(context.filesDir, FILE_NAME)

    fun saveCalibration(data: CalibrationData) {
        try {
            val json = JSONObject().apply {
                put("fovHDegrees", data.fovHDegrees)
                put("fovVDegrees", data.fovVDegrees)
                put("distanceCm", data.distanceCm)
                put("a4WidthPx", data.a4WidthPx)
                put("a4HeightPx", data.a4HeightPx)
                put("frameWidthPx", data.frameWidthPx)
                put("frameHeightPx", data.frameHeightPx)
                put("timestampMs", data.timestampMs)
            }
            calibrationFile.writeText(json.toString())
            Log.i(TAG, "Calibration enregistrée avec succès dans ${calibrationFile.absolutePath}")
        } catch (e: Exception) {
            Log.e(TAG, "Erreur lors de la sauvegarde de la calibration", e)
        }
    }

    fun loadCalibration(): CalibrationData? {
        val file = calibrationFile
        if (!file.exists()) return null

        return try {
            val jsonString = file.readText()
            val json = JSONObject(jsonString)

            CalibrationData(
                fovHDegrees = json.getDouble("fovHDegrees"),
                fovVDegrees = json.getDouble("fovVDegrees"),
                distanceCm = json.getDouble("distanceCm").toFloat(),
                a4WidthPx = json.getDouble("a4WidthPx").toFloat(),
                a4HeightPx = json.optDouble("a4HeightPx", 0.0).toFloat(),
                frameWidthPx = json.getInt("frameWidthPx"),
                frameHeightPx = json.getInt("frameHeightPx"),
                timestampMs = json.getLong("timestampMs")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Erreur lors de la lecture de la calibration", e)
            null
        }
    }

    fun clearCalibration() {
        try {
            val file = calibrationFile
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur lors de la suppression de la calibration", e)
        }
    }
}
