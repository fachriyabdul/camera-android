package id.fichy.camera.core.sizing

import android.graphics.ImageFormat
import android.hardware.camera2.params.StreamConfigurationMap
import android.util.Size
import kotlin.math.abs
import kotlin.math.max

internal object AnalysisSizeSelector {
    private const val MIN_SOURCE_LONG_EDGE = 640

    fun select(map: StreamConfigurationMap, previewSize: Size, targetLongEdge: Int): Size? {
        val choices = map.getOutputSizes(ImageFormat.YUV_420_888)?.toList().orEmpty()
        if (choices.isEmpty()) return null
        val selected = selectCandidate(
            choices = choices.map { it.toCandidate() },
            previewAspect = outputAspectRatio(previewSize),
            targetLongEdge = targetLongEdge,
        )
        return choices.firstOrNull { it.width == selected.width && it.height == selected.height }
    }

    fun selectCandidate(
        choices: List<CameraSizeCandidate>,
        previewAspect: Float,
        targetLongEdge: Int = MIN_SOURCE_LONG_EDGE,
    ): CameraSizeCandidate {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val matching = choices.filter { abs(outputAspectRatio(it) - previewAspect) <= OUTPUT_ASPECT_TOLERANCE }
        val pool = matching.ifEmpty {
            val closest = choices.minOf { abs(outputAspectRatio(it) - previewAspect) }
            choices.filter { abs(outputAspectRatio(it) - previewAspect) == closest }
        }
        val neededLongEdge = max(MIN_SOURCE_LONG_EDGE, targetLongEdge)
        val enough = pool.filter { max(it.width, it.height) >= neededLongEdge }
        return enough.minByOrNull { it.area } ?: pool.maxBy { it.area }
    }
}
