package com.example.flash_qam.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.flash_qam.model.CameraOpticsParams
import com.example.flash_qam.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalCamera2Interop::class)
class CameraController(
    private val context: Context,
    private val videoRepository: VideoRepository
) {

    companion object {
        private const val TAG = "CameraController"
    }

    private val cameraManager: CameraManager by lazy {
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    private val _opticsParams = MutableStateFlow(CameraOpticsParams())
    val opticsParams: StateFlow<CameraOpticsParams> = _opticsParams.asStateFlow()

    private val _availableCameraLensLabels = MutableStateFlow<List<String>>(emptyList())
    val availableCameraLensLabels: StateFlow<List<String>> = _availableCameraLensLabels.asStateFlow()

    fun bindCameraUseCases(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                setupCamera(lifecycleOwner, surfaceProvider)
            } catch (e: Exception) {
                Log.e(TAG, "Erreur initialisation CameraProvider", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun setupCamera(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider
    ) {
        val provider = cameraProvider ?: return
        provider.unbindAll()

        discoverLenses(provider)

        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        val previewBuilder = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
        val camera2Interop = Camera2Interop.Extender(previewBuilder)
        camera2Interop.setSessionCaptureCallback(object : android.hardware.camera2.CameraCaptureSession.CaptureCallback() {
            override fun onCaptureCompleted(
                session: android.hardware.camera2.CameraCaptureSession,
                request: CaptureRequest,
                result: TotalCaptureResult
            ) {
                super.onCaptureCompleted(session, request, result)
                updateOpticsFromCaptureResult(result)
            }
        })

        val preview = previewBuilder.build().also {
            it.setSurfaceProvider(surfaceProvider)
        }

        val qualitySelector = QualitySelector.from(
            Quality.FHD,
            FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)
        )
        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .build()

        videoCapture = VideoCapture.withOutput(recorder)

        try {
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                videoCapture
            )
            updateOpticsFromCameraInfo()
        } catch (e: Exception) {
            Log.e(TAG, "Erreur bindToLifecycle CameraX", e)
        }
    }

    fun unbindCamera() {
        try {
            cameraProvider?.unbindAll()
            camera = null
            videoCapture = null
        } catch (e: Exception) {
            Log.e(TAG, "Erreur unbindCamera CameraX", e)
        }
    }

    private fun discoverLenses(provider: ProcessCameraProvider) {
        val labels = mutableListOf<String>()
        labels.add("Principal")
        _availableCameraLensLabels.value = labels
    }

    private fun updateOpticsFromCameraInfo() {
        val cam = camera ?: return
        val cameraInfo2 = Camera2CameraInfo.from(cam.cameraInfo)

        val focals = cameraInfo2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val focal = focals?.minByOrNull { abs(it - 4.0f) } ?: 4.0f

        val sensorSize = cameraInfo2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        var sensorW = sensorSize?.width ?: 5.76f
        var sensorH = sensorSize?.height ?: 4.29f

        val activeArray = cameraInfo2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        val activeW = activeArray?.width() ?: 4032
        val activeH = activeArray?.height() ?: 3024

        if (focal >= 3.0f && (sensorW / focal) > 1.8f) {
            sensorW = focal * 1.44f
            sensorH = sensorW * (activeH.toFloat() / activeW.toFloat())
        }

        _opticsParams.value = _opticsParams.value.copy(
            physicalSensorWidthMm = sensorW,
            physicalSensorHeightMm = sensorH,
            activeArrayWidthPx = activeW,
            activeArrayHeightPx = activeH,
            physicalFocalLengthMm = focal,
            zoomRatio = 1.0f
        )
    }

    private val characteristicsCache = mutableMapOf<String, CameraCharacteristics>()
    private var cachedBackCameraIds: List<String>? = null

    private fun getBackCameraIds(): List<String> {
        return cachedBackCameraIds ?: run {
            val list = mutableListOf<String>()
            try {
                for (id in cameraManager.cameraIdList) {
                    val char = getCameraCharacteristics(id) ?: continue
                    val facing = char.get(CameraCharacteristics.LENS_FACING)
                    if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                        list.add(id)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur lors du répertoriage des caméras arrière", e)
            }
            cachedBackCameraIds = list
            list
        }
    }

    private fun getCameraCharacteristics(cameraId: String): CameraCharacteristics? {
        return characteristicsCache.getOrPut(cameraId) {
            try {
                cameraManager.getCameraCharacteristics(cameraId)
            } catch (e: Exception) {
                return null
            }
        }
    }

    private fun updateOpticsFromCaptureResult(result: TotalCaptureResult) {
        val captureFocal = result.get(TotalCaptureResult.LENS_FOCAL_LENGTH) ?: _opticsParams.value.physicalFocalLengthMm
        val cropRect: Rect? = result.get(TotalCaptureResult.SCALER_CROP_REGION)

        val activePhysicalId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            result.get(TotalCaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
        } else null

        var targetPhysicalId = activePhysicalId
        if (targetPhysicalId.isNullOrEmpty()) {
            try {
                for (id in getBackCameraIds()) {
                    val char = getCameraCharacteristics(id) ?: continue
                    val availableFocals = char.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    if (availableFocals != null && availableFocals.any { abs(it - captureFocal) < 0.2f }) {
                        targetPhysicalId = id
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur lors de la recherche du capteur physique par focale", e)
            }
        }

        var sensorW = _opticsParams.value.physicalSensorWidthMm
        var sensorH = _opticsParams.value.physicalSensorHeightMm
        var activeW = _opticsParams.value.activeArrayWidthPx
        var activeH = _opticsParams.value.activeArrayHeightPx
        var focal = captureFocal

        if (!targetPhysicalId.isNullOrEmpty()) {
            try {
                val pCharacteristics = getCameraCharacteristics(targetPhysicalId)
                if (pCharacteristics != null) {
                    val pSensorSize = pCharacteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    if (pSensorSize != null) {
                        sensorW = pSensorSize.width
                        sensorH = pSensorSize.height
                    }
                    val pActiveArray = pCharacteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
                    if (pActiveArray != null) {
                        activeW = pActiveArray.width()
                        activeH = pActiveArray.height()
                    }
                    val pFocals = pCharacteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    if (pFocals != null && pFocals.isNotEmpty()) {
                        focal = pFocals.minByOrNull { abs(it - captureFocal) } ?: pFocals.first()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur lors de la lecture des caractéristiques de l'objectif physique $targetPhysicalId", e)
            }
        }

        if (focal >= 3.0f && (sensorW / focal) > 1.8f) {
            sensorW = focal * 1.44f
            sensorH = sensorW * (activeH.toFloat() / activeW.toFloat())
        }

        val cropW = cropRect?.width() ?: activeW
        val cropH = cropRect?.height() ?: activeH

        val eisMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            result.get(TotalCaptureResult.CONTROL_VIDEO_STABILIZATION_MODE) == CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
        } else false

        _opticsParams.value = _opticsParams.value.copy(
            physicalSensorWidthMm = sensorW,
            physicalSensorHeightMm = sensorH,
            activeArrayWidthPx = activeW,
            activeArrayHeightPx = activeH,
            physicalFocalLengthMm = focal,
            cropRegionWidthPx = cropW,
            cropRegionHeightPx = cropH,
            zoomRatio = 1.0f,
            isEisActive = eisMode,
            activePhysicalCameraId = targetPhysicalId
        )
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        tempName: String,
        onEvent: (VideoRecordEvent) -> Unit
    ) {
        val capture = videoCapture ?: return

        activeRecording?.stop()

        val (collection, values) = videoRepository.preparePendingVideoOutputOptions(tempName)

        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            collection
        ).setContentValues(values).build()

        val pendingRecording = capture.output.prepareRecording(context, outputOptions)

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            try {
                pendingRecording.withAudioEnabled()
            } catch (e: Exception) {
                Log.w(TAG, "Impossible d'activer l'audio, bascule sur vidéo seule", e)
            }
        }

        val recording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                activeRecording = null
            }
            onEvent(event)
        }

        activeRecording = recording
    }

    @SuppressLint("MissingPermission")
    fun startPrivateRecording(
        tempFile: File,
        onEvent: (VideoRecordEvent) -> Unit
    ) {
        val capture = videoCapture ?: return

        activeRecording?.stop()

        val outputOptions = FileOutputOptions.Builder(tempFile).build()
        val pendingRecording = capture.output.prepareRecording(context, outputOptions)

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            try {
                pendingRecording.withAudioEnabled()
            } catch (e: Exception) {
                Log.w(TAG, "Impossible d'activer l'audio, bascule sur vidéo seule", e)
            }
        }

        val recording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                activeRecording = null
            }
            onEvent(event)
        }

        activeRecording = recording
    }

    fun stopRecording() {
        activeRecording?.stop()
    }
}
