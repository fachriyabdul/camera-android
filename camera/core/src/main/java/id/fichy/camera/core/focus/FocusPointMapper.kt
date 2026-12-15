package id.fichy.camera.core.focus

import id.fichy.camera.core.preview.PreviewTransformSnapshot
import android.os.Build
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

    fun effectiveZoom(sdkInt: Int, zoomRatio: Float): Float =
        if (sdkInt >= Build.VERSION_CODES.R) 1f else zoomRatio

    fun toSensorPoint(
        x: Float,
        y: Float,
        transform: PreviewTransformSnapshot?,
        sensorToDisplayDegrees: Int,
        mirrored: Boolean,
        zoomRatio: Float,
        activeAspect: Float? = null,
        streamAspect: Float? = null,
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
        val (cx, cy) = cropToStream(sx, sy, activeAspect, streamAspect)
        return SensorPoint(
            x = 0.5f + (cx - 0.5f) / zoomRatio,
            y = 0.5f + (cy - 0.5f) / zoomRatio,
        )
    }

    private fun cropToStream(
        x: Float,
        y: Float,
        activeAspect: Float?,
        streamAspect: Float?,
    ): Pair<Float, Float> {
        if (activeAspect == null || streamAspect == null || activeAspect <= 0f || streamAspect <= 0f) return x to y
        return if (streamAspect > activeAspect) {
            x to 0.5f + (y - 0.5f) * (activeAspect / streamAspect)
        } else {
            0.5f + (x - 0.5f) * (streamAspect / activeAspect) to y
        }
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
