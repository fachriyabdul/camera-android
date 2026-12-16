package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCharacteristics
import android.util.Range
import kotlin.math.abs

internal fun selectFixed30FpsRange(ranges: List<Range<Int>>): Range<Int>? =
    ranges.firstOrNull { it.lower == FIXED_FPS && it.upper == FIXED_FPS }

private const val FIXED_FPS = 30

internal fun selectStable30FpsRange(characteristics: CameraCharacteristics): Range<Int>? {
    val ranges = characteristics.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
        ?: return null
    return ranges.sortedWith(
        compareBy<Range<Int>>({ abs(30 - it.upper) }).thenBy { it.lower },
    ).firstOrNull()
}
