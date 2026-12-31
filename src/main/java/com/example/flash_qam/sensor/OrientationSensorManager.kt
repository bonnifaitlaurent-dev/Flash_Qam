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
import kotlin.math.atan2
import kotlin.math.sqrt

class OrientationSensorManager(context: Context) : SensorEventListener {

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val gravitySensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _currentOrientation = MutableStateFlow(OrientationData(0.0, 0.0, isAvailable = false))
    val currentOrientation: StateFlow<OrientationData> = _currentOrientation.asStateFlow()

    var displayRotation: Int = Surface.ROTATION_0

    private data class TimestampedOrientation(
        val timestampMs: Long,
        val pitch: Double,
        val roll: Double
    )

    private val historyBuffer = ArrayDeque<TimestampedOrientation>()
    private val bufferWindowMs = 5000L

    fun startListening() {
        if (gravitySensor != null) {
            sensorManager.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            _currentOrientation.value = OrientationData(0.0, 0.0, isAvailable = false)
        }
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != gravitySensor?.type) return

        val gx = event.values[0].toDouble()
        val gy = event.values[1].toDouble()
        val gz = event.values[2].toDouble()

        val denominator = sqrt(gx * gx + gy * gy).coerceAtLeast(0.0001)

        // Tangage (Pitch) : 0° vertical face à un mur en paysage, 90° posé à plat sur une table (visant le sol)
        val pitchDeg = Math.toDegrees(atan2(abs(gz), denominator))

        // Roulis (Roll) : 0° lorsque le smartphone en paysage est horizontal, amorti près de 90° à plat
        val rawRoll = Math.toDegrees(atan2(gy, abs(gx).coerceAtLeast(0.0001)))
        val pitchRad = Math.toRadians(pitchDeg)
        val rollDeg = rawRoll * kotlin.math.cos(pitchRad)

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
