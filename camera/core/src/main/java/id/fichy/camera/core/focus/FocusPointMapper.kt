package id.fichy.camera.core.focus

import id.fichy.camera.core.preview.PreviewTransformSnapshot
import kotlin.math.min
import kotlin.math.roundToInt

internal data class SensorPoint(val x: Float, val y: Float)

internal data class FocusRegion(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

internal object FocusPointMapper {
    const val REGION_FRACTION = 0.15f

    fun toSensorPoint(
        x: Float,
        y: Float,
        transform: PreviewTransformSnapshot?,
        sensorToDisplayDegrees: Int,
        mirrored: Boolean,
        zoomRatio: Float,
    ): SensorPoint? {
        if (!x.isFinite() || !y.isFinite() || x !in 0f..1f || y !in 0f..1f) return null
        if (transform == null || !transform.isValid) return null
        if (!zoomRatio.isFinite() || zoomRatio < 1f) return null

        val u0 = (x * transform.viewWidth - transform.dx) / transform.contentWidth
        val v = (y * transform.viewHeight - transform.dy) / transform.contentHeight
        if (u0 !in 0f..1f || v !in 0f..1f) return null
        val u = if (mirrored) 1f - u0 else u0

        val (sx, sy) = when (((sensorToDisplayDegrees % 360) + 360) % 360) {
            90 -> v to 1f - u
            180 -> 1f - u to 1f - v
            270 -> 1f - v to u
            else -> u to v
        }
        return SensorPoint(
            x = 0.5f + (sx - 0.5f) / zoomRatio,
            y = 0.5f + (sy - 0.5f) / zoomRatio,
        )
    }

    fun regionAround(
        point: SensorPoint,
        activeLeft: Int,
        activeTop: Int,
        activeWidth: Int,
        activeHeight: Int,
    ): FocusRegion {
        val side = (REGION_FRACTION * min(activeWidth, activeHeight)).roundToInt().coerceAtLeast(1)
        val left = (activeLeft + point.x * activeWidth - side / 2f).roundToInt()
            .coerceIn(activeLeft, activeLeft + activeWidth - side)
        val top = (activeTop + point.y * activeHeight - side / 2f).roundToInt()
            .coerceIn(activeTop, activeTop + activeHeight - side)
        return FocusRegion(left, top, side, side)
    }
}
