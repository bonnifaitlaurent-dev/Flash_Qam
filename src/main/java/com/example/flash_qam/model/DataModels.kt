package com.example.flash_qam.model

import android.net.Uri

enum class AppScreen {
    HOME,
    ACQUISITION,
    CALIBRATION
}

data class OrientationData(
    val pitch: Double, // degrees (-90 to +90)
    val roll: Double,  // degrees (-180 to +180)
    val isDegenerateVertical: Boolean = false,
    val isAvailable: Boolean = true
)

data class CameraOpticsParams(
    val physicalSensorWidthMm: Float = 5.76f,
    val physicalSensorHeightMm: Float = 4.29f,
    val activeArrayWidthPx: Int = 4032,
    val activeArrayHeightPx: Int = 3024,
    val physicalFocalLengthMm: Float = 4.0f,
    val cropRegionWidthPx: Int = 4032,
    val cropRegionHeightPx: Int = 2268,
    val zoomRatio: Float = 1.0f,
    val videoWidthPx: Int = 1920,
    val videoHeightPx: Int = 1080,
    val isEisActive: Boolean = false,
    val activePhysicalCameraId: String? = null
)

data class FovResult(
    val fovHDegrees: Double,
    val fovVDegrees: Double,
    val effectiveFocalLengthMm: Float,
    val focalLength35mmEquivalentMm: Float
)

data class CalibrationData(
    val fovHDegrees: Double,
    val fovVDegrees: Double,
    val distanceCm: Float,
    val a4WidthPx: Float,
    val a4HeightPx: Float,
    val frameWidthPx: Int,
    val frameHeightPx: Int,
    val timestampMs: Long
)

data class AcquisitionMetadata(
    val baseName: String,
    val versionSuffix: String,
    val mdFileName: String,
    val timestampStr: String,
    val videoFileName: String,
    val grpFileName: String,
    val pitchDeg: Double?,
    val rollDeg: Double?,
    val fovHDegrees: Double?,
    val fovVDegrees: Double?,
    val waterDistanceMeters: Float,
    val waterHeightMeters: Float,
    val comment: String
)

sealed class RecordingUiState {
    object Idle : RecordingUiState()
    data class Recording(val durationMs: Long) : RecordingUiState()
    data class Measuring(val durationMs: Long) : RecordingUiState()
    data class PendingWaterDistance(
        val outputUri: Uri,
        val timestampMs: Long,
        val orientation: OrientationData?,
        val fovResult: FovResult?
    ) : RecordingUiState()
    data class Finalizing(val info: String) : RecordingUiState()
    data class Finished(val finalFileName: String, val fileUri: Uri?) : RecordingUiState()
    data class Error(val message: String) : RecordingUiState()
}
