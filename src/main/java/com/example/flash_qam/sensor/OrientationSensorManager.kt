package com.example.flash_qam.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.example.flash_qam.model.OrientationData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import kotlin.math.abs

class OrientationSensorManager(context: Context) : SensorEventListener {

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val rotationVectorSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)

    private val _currentOrientation = MutableStateFlow(OrientationData(0.0, 0.0, isAvailable = false))
    val currentOrientation: StateFlow<OrientationData> = _currentOrientation.asStateFlow()

    var displayRotation: Int = Surface.ROTATION_0

    private data class TimestampedOrientation(
        val timestampMs: Long,
        val pitch: Double,
        val roll: Double
    )

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationValues = FloatArray(3)

    private val historyBuffer = ArrayDeque<TimestampedOrientation>()
    private val bufferWindowMs = 5000L

    fun startListening() {
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            _currentOrientation.value = OrientationData(0.0, 0.0, isAvailable = false)
        }
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != rotationVectorSensor?.type) return

        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

        when (displayRotation) {
            Surface.ROTATION_90 -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_Y,
                    SensorManager.AXIS_MINUS_X,
                    remappedMatrix
                )
            }
            Surface.ROTATION_270 -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_MINUS_Y,
                    SensorManager.AXIS_X,
                    remappedMatrix
                )
            }
            Surface.ROTATION_180 -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_MINUS_X,
                    SensorManager.AXIS_MINUS_Y,
                    remappedMatrix
                )
            }
            else -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_X,
                    SensorManager.AXIS_Y,
                    remappedMatrix
                )
            }
        }

        SensorManager.getOrientation(remappedMatrix, orientationValues)

        val rawPitchDeg = abs(Math.toDegrees(orientationValues[1].toDouble()))
        val pitchDeg = abs(90.0 - rawPitchDeg)
        val rollDeg = Math.toDegrees(orientationValues[2].toDouble())

        val isDegenerate = abs(pitchDeg) > 85.0

        val orientationData = OrientationData(
            pitch = pitchDeg,
            roll = rollDeg,
            isDegenerateVertical = isDegenerate,
            isAvailable = true
        )

        _currentOrientation.value = orientationData

        val nowMs = System.currentTimeMillis()
        synchronized(historyBuffer) {
            historyBuffer.addLast(TimestampedOrientation(nowMs, pitchDeg, rollDeg))
            while (historyBuffer.isNotEmpty() && (nowMs - historyBuffer.first.timestampMs) > bufferWindowMs) {
                historyBuffer.removeFirst()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun getSmoothedOrientationAroundWindow(targetTimestampMs: Long, halfWindowMs: Long = 250L): OrientationData {
        synchronized(historyBuffer) {
            val matchingEntries = historyBuffer.filter {
                abs(it.timestampMs - targetTimestampMs) <= halfWindowMs
            }

            if (matchingEntries.isEmpty()) {
                return _currentOrientation.value
            }

            val avgPitch = matchingEntries.map { it.pitch }.average()
            val avgRoll = matchingEntries.map { it.roll }.average()

            return OrientationData(
                pitch = abs(avgPitch),
                roll = avgRoll,
                isDegenerateVertical = abs(avgPitch) > 85.0,
                isAvailable = true
            )
        }
    }
}
