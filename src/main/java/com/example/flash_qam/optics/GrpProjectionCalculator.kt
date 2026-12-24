package com.example.flash_qam.optics

import com.example.flash_qam.model.FovResult
import com.example.flash_qam.model.OrientationData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class GrpPoint(
    val x: Double,
    val y: Double,
    val z: Double = -999.0,
    val i: Int,
    val j: Int
)

object GrpProjectionCalculator {

    fun calculateAndFormatGrp(
        timestampMs: Long,
        orientation: OrientationData?,
        fovResult: FovResult?,
        waterDistanceMeters: Float,
        waterHeightMeters: Float = -999.0f
    ): Pair<String, String> {
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        val fileName = "${dateStr}-GRP.dat"
        val content = calculateGrpContent(orientation, fovResult, waterDistanceMeters, waterHeightMeters)
        return Pair(fileName, content)
    }

    fun calculateGrpContent(
        orientation: OrientationData?,
        fovResult: FovResult?,
        waterDistanceMeters: Float,
        waterHeightMeters: Float = -999.0f
    ): String {
        val d = waterDistanceMeters.toDouble().coerceAtLeast(0.1)
        val zVal = waterHeightMeters.toDouble()
        val flashQamPitch = orientation?.pitch ?: 90.0
        val pitchRad = Math.toRadians(90.0 - flashQamPitch)
        val rollRad = Math.toRadians(orientation?.roll ?: 0.0)

        val fovHRad = Math.toRadians(fovResult?.fovHDegrees ?: 60.0)
        val fovVRad = Math.toRadians(fovResult?.fovVDegrees ?: 40.0)

        val tanHalfFovH = tan(fovHRad / 2.0)
        val tanHalfFovV = tan(fovVRad / 2.0)

        // Bottom-Left: i = 0 (u = -1), target v = -1 (j = 1080)
        val blPoint = calculateBottomPoint(-1.0, 0, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d, zVal)

        // Bottom-Right: i = 1920 (u = +1), target v = -1 (j = 1080)
        val brPoint = calculateBottomPoint(1.0, 1920, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d, zVal)

        // Top-Left: i = 0 (u = -1), target v = +1 (j = 0)
        val tlPoint = calculateTopPoint(-1.0, 0, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d, zVal)

        // Top-Right: i = 1920 (u = +1), target v = +1 (j = 0)
        val trPoint = calculateTopPoint(1.0, 1920, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d, zVal)

        val sb = StringBuilder()
        sb.append("GRP\n")
        sb.append("4\n")
        sb.append("x\ty\tz\ti\tj\n")

        appendPointLine(sb, blPoint)
        appendPointLine(sb, tlPoint)
        appendPointLine(sb, trPoint)
        appendPointLine(sb, brPoint)

        return sb.toString()
    }

    private fun appendPointLine(sb: StringBuilder, point: GrpPoint) {
        val xStr = String.format(Locale.US, "%.2f", point.x)
        val yStr = String.format(Locale.US, "%.2f", point.y)
        val zStr = String.format(Locale.US, "%.2f", point.z)
        sb.append("$xStr\t$yStr\t$zStr\t${point.i}\t${point.j}\n")
    }

    private fun calculateBottomPoint(
        u: Double,
        i: Int,
        tanHalfFovH: Double,
        tanHalfFovV: Double,
        pitchRad: Double,
        rollRad: Double,
        d: Double,
        zVal: Double
    ): GrpPoint {
        val (xNadir, yNadir) = projectRay(u, -1.0, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d)

        if (yNadir != null && xNadir != null && yNadir >= -100.0 && yNadir <= 100.0) {
            return GrpPoint(xNadir, yNadir, zVal, i, 1080)
        }

        if (yNadir != null && xNadir != null && yNadir < -100.0) {
            // Search v_subst in [-1.0, 1.0] where Y_nadir == -100.0
            var lowV = -1.0
            var highV = 1.0
            var bestV = -1.0
            var bestXNadir = xNadir ?: (u * d * tanHalfFovH)

            for (_step in 0..30) {
                val midV = (lowV + highV) / 2.0
                val (curX, curY) = projectRay(u, midV, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d)
                if (curY == null || curY < -100.0) {
                    lowV = midV
                } else {
                    bestV = midV
                    if (curX != null) bestXNadir = curX
                    highV = midV
                }
            }

            val jSubst = ((540.0 - bestV * 540.0)).toInt().coerceIn(0, 1080)
            return GrpPoint(bestXNadir, -100.0, zVal, i, jSubst)
        }

        val px = xNadir ?: (u * d * tanHalfFovH)
        val py = yNadir ?: (-1.0 * d * tanHalfFovV)
        return GrpPoint(px, py, zVal, i, 1080)
    }

    private fun calculateTopPoint(
        u: Double,
        i: Int,
        tanHalfFovH: Double,
        tanHalfFovV: Double,
        pitchRad: Double,
        rollRad: Double,
        d: Double,
        zVal: Double
    ): GrpPoint {
        val (xNadir, yNadir) = projectRay(u, 1.0, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d)

        if (yNadir != null && xNadir != null && yNadir <= 100.0 && yNadir >= -100.0) {
            return GrpPoint(xNadir, yNadir, zVal, i, 0)
        }

        // Search v_subst in [-1.0, 1.0] where Y_nadir == 100.0
        var lowV = -1.0
        var highV = 1.0
        var bestV = 1.0
        var bestXNadir = xNadir ?: (u * d * tanHalfFovH)

        for (_step in 0..30) {
            val midV = (lowV + highV) / 2.0
            val (curX, curY) = projectRay(u, midV, tanHalfFovH, tanHalfFovV, pitchRad, rollRad, d)
            if (curY == null || curY > 100.0) {
                highV = midV
            } else {
                bestV = midV
                if (curX != null) bestXNadir = curX
                lowV = midV
            }
        }

        val jSubst = ((540.0 - bestV * 540.0)).toInt().coerceIn(0, 1080)
        return GrpPoint(bestXNadir, 100.0, zVal, i, jSubst)
    }

    private fun projectRay(
        u: Double,
        v: Double,
        tanHalfFovH: Double,
        tanHalfFovV: Double,
        pitchRad: Double,
        rollRad: Double,
        d: Double
    ): Pair<Double?, Double?> {
        val cx = u * tanHalfFovH
        val cy = -v * tanHalfFovV
        val cz = -1.0

        val cosRoll = cos(rollRad)
        val sinRoll = sin(rollRad)

        val x1 = cx * cosRoll + cz * sinRoll
        val y1 = cy
        val z1 = -cx * sinRoll + cz * cosRoll

        val cosPitch = cos(pitchRad)
        val sinPitch = sin(pitchRad)

        val dx = x1
        val dy = y1 * cosPitch - z1 * sinPitch
        val dz = y1 * sinPitch + z1 * cosPitch

        if (dz >= -0.001) {
            return Pair(null, null)
        }

        val t = -d / dz
        val xNadir = t * dx
        val yNadir = t * dy

        return Pair(xNadir, yNadir)
    }
}
