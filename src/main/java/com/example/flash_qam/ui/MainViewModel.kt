package com.example.flash_qam.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.camera.video.VideoRecordEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.flash_qam.camera.CameraController
import com.example.flash_qam.model.AcquisitionMetadata
import com.example.flash_qam.model.CalibrationData
import com.example.flash_qam.model.FovResult
import com.example.flash_qam.model.OrientationData
import com.example.flash_qam.model.RecordingUiState
import com.example.flash_qam.optics.FileNamer
import com.example.flash_qam.optics.FovCalculator
import com.example.flash_qam.optics.GrpProjectionCalculator
import com.example.flash_qam.repository.CalibrationRepository
import com.example.flash_qam.repository.VideoRepository
import com.example.flash_qam.sensor.OrientationSensorManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val videoRepository = VideoRepository(application)
    val cameraController = CameraController(application, videoRepository)
    val sensorManager = OrientationSensorManager(application)
    val calibrationRepository = CalibrationRepository(application)

    private val prefs = application.getSharedPreferences("flash_qam_prefs", Context.MODE_PRIVATE)

    var lastWaterDistanceMeters: Float
        get() = prefs.getFloat("last_water_distance_meters", 1.5f)
        set(value) {
            prefs.edit().putFloat("last_water_distance_meters", value).apply()
        }

    private val _recordingUiState = MutableStateFlow<RecordingUiState>(RecordingUiState.Idle)
    val recordingUiState: StateFlow<RecordingUiState> = _recordingUiState.asStateFlow()

    private val _liveFovResult = MutableStateFlow<FovResult?>(null)
    val liveFovResult: StateFlow<FovResult?> = _liveFovResult.asStateFlow()

    private val _calibrationData = MutableStateFlow<CalibrationData?>(null)
    val calibrationData: StateFlow<CalibrationData?> = _calibrationData.asStateFlow()

    private val _savedAcquisitions = MutableStateFlow<List<AcquisitionMetadata>>(emptyList())
    val savedAcquisitions: StateFlow<List<AcquisitionMetadata>> = _savedAcquisitions.asStateFlow()

    private val _currentScreen = MutableStateFlow<com.example.flash_qam.model.AppScreen>(com.example.flash_qam.model.AppScreen.HOME)
    val currentScreen: StateFlow<com.example.flash_qam.model.AppScreen> = _currentScreen.asStateFlow()

    private var recordStartTimestampMs: Long = 0L
    private var capturedOrientationAtTwoSec: OrientationData? = null
    private var capturedFovResultAtTwoSec: FovResult? = null

    private var timerJob: Job? = null

    init {
        sensorManager.startListening()
        refreshCalibrationData()

        viewModelScope.launch {
            cameraController.opticsParams.collect { params ->
                updateFovResult(params)
            }
        }
    }

    fun navigateTo(screen: com.example.flash_qam.model.AppScreen) {
        _currentScreen.value = screen
        if (screen == com.example.flash_qam.model.AppScreen.HOME) {
            cameraController.unbindCamera()
        }
    }

    fun refreshCalibrationData() {
        _calibrationData.value = calibrationRepository.loadCalibration()
        updateFovResult(cameraController.opticsParams.value)
    }

    fun saveCalibration(data: CalibrationData) {
        calibrationRepository.saveCalibration(data)
        refreshCalibrationData()
    }

    fun resetRecordingUiState() {
        _recordingUiState.value = RecordingUiState.Idle
    }

    fun cleanUpCalibrationTempData(uri: Uri?, bitmap: Bitmap?) {
        try {
            bitmap?.recycle()
        } catch (_: Exception) {}
        try {
            if (uri != null && uri.scheme == "file") {
                val file = File(uri.path ?: "")
                if (file.exists()) {
                    file.delete()
                }
            }
        } catch (_: Exception) {}
        resetRecordingUiState()
    }

    private fun updateFovResult(params: com.example.flash_qam.model.CameraOpticsParams) {
        val calib = _calibrationData.value
        if (calib != null) {
            _liveFovResult.value = FovResult(
                fovHDegrees = calib.fovHDegrees,
                fovVDegrees = calib.fovVDegrees,
                effectiveFocalLengthMm = params.physicalFocalLengthMm,
                focalLength35mmEquivalentMm = params.physicalFocalLengthMm * 6.0f
            )
        } else {
            _liveFovResult.value = null
        }
    }

    fun startStopRecording() {
        val currentState = _recordingUiState.value
        if (currentState is RecordingUiState.Idle || currentState is RecordingUiState.Finished) {
            if (_calibrationData.value == null) {
                _recordingUiState.value = RecordingUiState.Error("Calibration requise")
                return
            }
            startRecording()
        } else if (currentState is RecordingUiState.Recording || currentState is RecordingUiState.Measuring) {
            stopRecording()
        }
    }

    private fun startRecording() {
        recordStartTimestampMs = System.currentTimeMillis()
        capturedOrientationAtTwoSec = null
        capturedFovResultAtTwoSec = null

        val tempFileName = "TEMP_${recordStartTimestampMs}.mp4"

        _recordingUiState.value = RecordingUiState.Recording(0L)

        // Launch 2-second measurement timer
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            val startTime = SystemClock.elapsedRealtime()

            // Update timer every 100ms
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - startTime
                val currentUiState = _recordingUiState.value

                if (elapsed >= 2000L && capturedOrientationAtTwoSec == null) {
                    // Freeze measurement at T0 + 2s
                    val targetMs = recordStartTimestampMs + 2000L
                    capturedOrientationAtTwoSec = sensorManager.getSmoothedOrientationAroundWindow(targetMs)
                    capturedFovResultAtTwoSec = _liveFovResult.value
                        ?: FovCalculator.calculateFov(cameraController.opticsParams.value)

                    _recordingUiState.value = RecordingUiState.Measuring(elapsed)
                } else if (currentUiState is RecordingUiState.Recording) {
                    _recordingUiState.value = RecordingUiState.Recording(elapsed)
                } else if (currentUiState is RecordingUiState.Measuring) {
                    _recordingUiState.value = RecordingUiState.Measuring(elapsed)
                }

                delay(100)
            }
        }

        cameraController.startRecording(tempFileName) { event ->
            handleVideoRecordEvent(event)
        }
    }

    fun startCalibrationRecording() {
        recordStartTimestampMs = System.currentTimeMillis()
        val tempFile = videoRepository.getPrivateTempVideoFile("calib_temp.mp4")
        val tempUri = Uri.fromFile(tempFile)

        _recordingUiState.value = RecordingUiState.Recording(0L)

        // Launch 1.5-second automatic timer that automatically stops recording
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            val startTime = SystemClock.elapsedRealtime()
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - startTime
                if (elapsed >= 1500L) {
                    stopRecording()
                    break
                } else {
                    _recordingUiState.value = RecordingUiState.Recording(elapsed)
                }
                delay(100)
            }
        }

        cameraController.startPrivateRecording(tempFile) { event ->
            handleCalibrationRecordEvent(event, tempUri)
        }
    }

    private fun handleCalibrationRecordEvent(event: VideoRecordEvent, tempUri: Uri) {
        when (event) {
            is VideoRecordEvent.Start -> {
                recordStartTimestampMs = System.currentTimeMillis()
            }
            is VideoRecordEvent.Finalize -> {
                timerJob?.cancel()
                val uri = event.outputResults.outputUri.takeIf { it != Uri.EMPTY } ?: tempUri
                _recordingUiState.value = RecordingUiState.Finished("CALIB", uri)
            }
        }
    }

    fun submitWaterDistanceAndFinalize(distanceMeters: Float, waterHeightMeters: Float = -999.0f, comment: String = "") {
        val pendingState = _recordingUiState.value as? RecordingUiState.PendingWaterDistance ?: return
        _recordingUiState.value = RecordingUiState.Finalizing("Traitements et renommage...")

        // Save for pre-filling next time
        lastWaterDistanceMeters = distanceMeters

        val finalFileName = FileNamer.generateFileName(pendingState.timestampMs)
        val isSensorAvailable = pendingState.orientation != null && pendingState.orientation.isAvailable

        // Only calculate 3D GRP Projection & Generate DAT file IF sensors are available
        if (isSensorAvailable) {
            val (datFileName, datContent) = GrpProjectionCalculator.calculateAndFormatGrp(
                timestampMs = pendingState.timestampMs,
                orientation = pendingState.orientation,
                fovResult = pendingState.fovResult,
                waterDistanceMeters = distanceMeters,
                waterHeightMeters = waterHeightMeters
            )
            videoRepository.saveDatFile(datFileName, datContent)
        }

        // Generate Metadata TXT file (Fichier_GRP=NA, Pitch_deg=NA, Roll_deg=NA if sensors unavailable)
        val mdFileName = FileNamer.generateMetadataFileName(pendingState.timestampMs)
        val mdContent = FileNamer.generateMetadataContent(
            timestampMs = pendingState.timestampMs,
            orientation = pendingState.orientation,
            fovResult = pendingState.fovResult,
            waterDistanceMeters = distanceMeters,
            waterHeightMeters = waterHeightMeters,
            comment = comment
        )

        videoRepository.saveMetadataFile(mdFileName, mdContent)

        val resultFileName = videoRepository.finalizeAndRenameVideo(pendingState.outputUri, finalFileName)
        _recordingUiState.value = RecordingUiState.Finished(resultFileName, pendingState.outputUri)
    }

    private fun stopRecording() {
        cameraController.stopRecording()
    }

    private fun handleVideoRecordEvent(event: VideoRecordEvent) {
        when (event) {
            is VideoRecordEvent.Start -> {
                recordStartTimestampMs = System.currentTimeMillis()
            }
            is VideoRecordEvent.Finalize -> {
                timerJob?.cancel()

                val uri = event.outputResults.outputUri

                if (!event.hasError() && uri != Uri.EMPTY) {
                    val durationMs = event.recordingStats.recordedDurationNanos / 1000000L

                    val orientationToUse = capturedOrientationAtTwoSec
                        ?: if (durationMs < 2000L) sensorManager.currentOrientation.value else null

                    val fovToUse = capturedFovResultAtTwoSec
                        ?: _liveFovResult.value
                        ?: FovCalculator.calculateFov(cameraController.opticsParams.value)

                    _recordingUiState.value = RecordingUiState.PendingWaterDistance(
                        outputUri = uri,
                        timestampMs = recordStartTimestampMs,
                        orientation = orientationToUse,
                        fovResult = fovToUse
                    )
                } else {
                    val errDetail = when (event.error) {
                        VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "Aucune donnée enregistrée (code 9)"
                        VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED -> "Échec encodage vidéo (code 6)"
                        VideoRecordEvent.Finalize.ERROR_RECORDER_ERROR -> "Erreur matériel enregistreur (code 7)"
                        VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> "Espace stockage insuffisant (code 3)"
                        VideoRecordEvent.Finalize.ERROR_RECORDING_GARBAGE_COLLECTED -> "Nettoyage mémoire prématuré (code 8)"
                        else -> "Erreur enregistrement vidéo (code ${event.error})"
                    }
                    _recordingUiState.value = RecordingUiState.Error(errDetail)
                }
            }
        }
    }

    fun loadSavedAcquisitions() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = videoRepository.listMetadataFiles()
            _savedAcquisitions.value = list
        }
    }

    fun recalculateAndSaveGrp(
        metadata: AcquisitionMetadata,
        newDistanceMeters: Float,
        newWaterHeightMeters: Float,
        newComment: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val versionSuffix = videoRepository.getNextVersionSuffix(metadata.baseName)
            val newBaseNameWithVersion = "${metadata.baseName}$versionSuffix"

            val newGrpFileName = "${newBaseNameWithVersion}-GRP.dat"
            val newMdFileName = "${newBaseNameWithVersion}-MD.txt"

            val orientation = if (metadata.pitchDeg != null && metadata.rollDeg != null) {
                OrientationData(pitch = metadata.pitchDeg, roll = metadata.rollDeg, isAvailable = true)
            } else {
                null
            }

            val fovResult = if (metadata.fovHDegrees != null && metadata.fovVDegrees != null) {
                FovResult(
                    fovHDegrees = metadata.fovHDegrees,
                    fovVDegrees = metadata.fovVDegrees,
                    effectiveFocalLengthMm = 4.0f,
                    focalLength35mmEquivalentMm = 24.0f
                )
            } else {
                null
            }

            val grpContent = GrpProjectionCalculator.calculateGrpContent(
                orientation = orientation,
                fovResult = fovResult,
                waterDistanceMeters = newDistanceMeters,
                waterHeightMeters = newWaterHeightMeters
            )

            val pitchStr = metadata.pitchDeg?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "NA"
            val rollStr = metadata.rollDeg?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "NA"
            val hFovStr = metadata.fovHDegrees?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "NA"
            val vFovStr = metadata.fovVDegrees?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "NA"
            val distStr = String.format(java.util.Locale.US, "%.2f", newDistanceMeters)
            val heightStr = String.format(java.util.Locale.US, "%.2f", newWaterHeightMeters)
            val commentStr = if (newComment.isBlank()) "Aucun" else newComment.trim()

            val mdContent = """
                |[GENERAL]
                |Horodatage=${metadata.timestampStr}
                |Fichier_Video=${metadata.videoFileName}
                |Fichier_GRP=${newGrpFileName}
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

            val grpSaved = videoRepository.saveDatFile(newGrpFileName, grpContent)
            val mdSaved = videoRepository.saveMetadataFile(newMdFileName, mdContent)

            withContext(Dispatchers.Main) {
                if (grpSaved && mdSaved) {
                    _recordingUiState.value = RecordingUiState.Finished(newGrpFileName, null)
                } else {
                    _recordingUiState.value = RecordingUiState.Error("Échec lors de la sauvegarde du fichier recalculé")
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        sensorManager.stopListening()
    }
}
