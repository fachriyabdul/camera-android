package id.fichy.camera.core.sizing

import android.util.Size
import id.fichy.camera.core.api.config.CameraResolutionPreference
import kotlin.math.abs
import kotlin.math.min

internal object OutputSizeSelector {
    fun select(
        choices: List<Size>,
        preferredAspect: Float,
        preference: CameraResolutionPreference,
    ): Size {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val selected = selectCandidate(
            choices = choices.map { it.toCandidate() },
            preferredAspect = preferredAspect,
            preference = preference,
        )
        return choices.firstOrNull { it.width == selected.width && it.height == selected.height }
            ?: Size(selected.width, selected.height)
    }

    fun selectCandidate(
        choices: List<CameraSizeCandidate>,
        preferredAspect: Float,
        preference: CameraResolutionPreference,
    ): CameraSizeCandidate {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val candidates = aspectMatchingOrAll(choices, preferredAspect)
        fun aspectDelta(size: CameraSizeCandidate): Float = abs(outputAspectRatio(size) - preferredAspect)
        return when (preference) {
            CameraResolutionPreference.Auto -> candidates.minWith(
                compareBy<CameraSizeCandidate>({ aspectDelta(it) }).thenByDescending { it.area },
            )

            CameraResolutionPreference.Lowest -> candidates.minWith(
                compareBy<CameraSizeCandidate>({ it.area }).thenBy { aspectDelta(it) },
            )

            CameraResolutionPreference.Highest -> candidates.minWith(
                compareByDescending<CameraSizeCandidate> { it.area }.thenBy { aspectDelta(it) },
            )

            is CameraResolutionPreference.Preset -> candidates.minWith(
                compareBy<CameraSizeCandidate>({ abs(min(it.width, it.height) - preference.preset.shortEdge) })
                    .thenBy { aspectDelta(it) }
                    .thenByDescending { it.area },
            )
        }
    }
}
