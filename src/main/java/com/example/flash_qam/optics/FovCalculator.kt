package com.example.flash_qam.optics

import com.example.flash_qam.model.CameraOpticsParams
import com.example.flash_qam.model.FovResult
import kotlin.math.atan
import kotlin.math.tan

object FovCalculator {

    fun calculateFov(params: CameraOpticsParams): FovResult {
        val focal = params.physicalFocalLengthMm.toDouble().coerceAtLeast(0.1)

        val wActive = params.activeArrayWidthPx.toDouble().coerceAtLeast(1.0)
        val hActive = params.activeArrayHeightPx.toDouble().coerceAtLeast(1.0)

        val wCrop = params.cropRegionWidthPx.toDouble().coerceAtMost(wActive).coerceAtLeast(1.0)
        val hCrop = params.cropRegionHeightPx.toDouble().coerceAtMost(hActive).coerceAtLeast(1.0)

        val sensorW = params.physicalSensorWidthMm.toDouble().coerceAtLeast(0.1)
        val sensorH = params.physicalSensorHeightMm.toDouble().coerceAtLeast(0.1)

        val effectiveSensorW = sensorW * (wCrop / wActive)
        val effectiveSensorH = sensorH * (hCrop / hActive)

        val hFovRad = 2.0 * atan(effectiveSensorW / (2.0 * focal))
        val vFovRad = 2.0 * atan(effectiveSensorH / (2.0 * focal))

        val hFovDeg = Math.toDegrees(hFovRad)
        val vFovDeg = Math.toDegrees(vFovRad)

        val focal35mm = (focal * (36.0 / sensorW)).toFloat()

        return FovResult(
            fovHDegrees = hFovDeg,
            fovVDegrees = vFovDeg,
            effectiveFocalLengthMm = focal.toFloat(),
            focalLength35mmEquivalentMm = focal35mm
        )
    }
}
