package id.fichy.camera.core.zoom

import kotlin.math.roundToInt

internal data class ZoomCropRegion(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

internal object CameraZoomCalculator {
    const val MIN_RATIO = 1f
    const val MAX_APP_RATIO = 5f

    fun maxRatio(hardwareMaxRatio: Float?): Float {
        val hardware = hardwareMaxRatio?.takeIf { it.isFinite() } ?: MIN_RATIO
        return hardware.coerceIn(MIN_RATIO, MAX_APP_RATIO)
    }

    fun clamp(ratio: Float, maxRatio: Float): Float {
        if (!ratio.isFinite()) return MIN_RATIO
        return ratio.coerceIn(MIN_RATIO, maxOf(MIN_RATIO, maxRatio))
    }

    fun cropRegion(
        activeLeft: Int,
        activeTop: Int,
        activeWidth: Int,
        activeHeight: Int,
        ratio: Float,
    ): ZoomCropRegion {
        val safeRatio = clamp(ratio, MAX_APP_RATIO)
        val cropWidth = (activeWidth / safeRatio).roundToInt().coerceIn(1, activeWidth)
        val cropHeight = (activeHeight / safeRatio).roundToInt().coerceIn(1, activeHeight)
        val left = activeLeft + (activeWidth - cropWidth) / 2
        val top = activeTop + (activeHeight - cropHeight) / 2
        return ZoomCropRegion(
            left = left,
            top = top,
            right = left + cropWidth,
            bottom = top + cropHeight,
        )
    }
}
