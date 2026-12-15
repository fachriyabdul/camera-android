package id.fichy.camera.core.sizing

import android.util.Size
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal const val OUTPUT_ASPECT_TOLERANCE = 0.03f

internal data class CameraSizeCandidate(
    val width: Int,
    val height: Int,
) {
    val area: Long = width.toLong() * height.toLong()
}

internal fun Size.toCandidate(): CameraSizeCandidate =
    CameraSizeCandidate(width = width, height = height)

internal fun outputAspectRatio(size: CameraSizeCandidate): Float =
    max(size.width, size.height).toFloat() / min(size.width, size.height).toFloat()

internal fun outputAspectRatio(size: Size): Float = outputAspectRatio(size.toCandidate())

internal fun aspectMatchingOrAll(
    choices: List<CameraSizeCandidate>,
    preferredAspect: Float,
): List<CameraSizeCandidate> =
    choices.filter { abs(outputAspectRatio(it) - preferredAspect) <= OUTPUT_ASPECT_TOLERANCE }
        .ifEmpty { choices }
