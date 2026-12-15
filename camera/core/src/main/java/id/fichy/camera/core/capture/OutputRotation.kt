package id.fichy.camera.core.capture

import id.fichy.camera.core.api.config.OutputRotationMode
import kotlin.math.abs

private const val SNAP_THRESHOLD_DEGREES = 55

internal fun snapDeviceDegrees(raw: Int, current: Int?): Int? {
    if (raw < 0) return current
    if (current != null) {
        val distance = abs(raw - current) % 360
        if (minOf(distance, 360 - distance) <= SNAP_THRESHOLD_DEGREES) return current
    }
    return (raw + 45) / 90 * 90 % 360
}

internal fun outputDeviceDegrees(
    mode: OutputRotationMode,
    deviceDegrees: Int?,
    isPortrait: (Int) -> Boolean,
): Int? {
    val portrait = when (mode) {
        OutputRotationMode.Auto -> return deviceDegrees
        OutputRotationMode.Portrait -> true
        OutputRotationMode.Landscape -> false
    }
    return deviceDegrees?.takeIf { isPortrait(it) == portrait }
        ?: listOf(0, 90).first { isPortrait(it) == portrait }
}

internal fun turnFromPreview(displayDegrees: Int, deviceDegrees: Int?): Int =
    if (deviceDegrees == null) 0 else (displayDegrees + deviceDegrees) % 360
