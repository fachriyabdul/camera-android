package id.fichy.camera.core.sizing

import android.graphics.ImageFormat
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.MediaRecorder
import android.util.Size
import id.fichy.camera.core.api.config.CameraResolutionCapabilities
import id.fichy.camera.core.api.config.CameraResolutionOption
import id.fichy.camera.core.api.config.CameraResolutionPreference
import id.fichy.camera.core.api.config.CameraResolutionPreset
import id.fichy.camera.core.api.config.CameraResolutionSize
import kotlin.math.min

internal object ResolutionOptionsBuilder {
    fun capabilities(
        map: StreamConfigurationMap,
        photoAspect: Float,
        videoAspect: Float,
    ): CameraResolutionCapabilities {
        val photoChoices = map.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
        val videoChoices = runCatching {
            map.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
        }.getOrDefault(emptyList())
        return CameraResolutionCapabilities(
            photoOptions = options(photoChoices, photoAspect),
            videoOptions = options(videoChoices, videoAspect),
        )
    }

    fun options(
        choices: List<Size>,
        preferredAspect: Float,
    ): List<CameraResolutionOption> =
        optionsForCandidates(choices.map { it.toCandidate() }, preferredAspect)

    fun optionsForCandidates(
        choices: List<CameraSizeCandidate>,
        preferredAspect: Float,
    ): List<CameraResolutionOption> {
        if (choices.isEmpty()) return emptyList()
        val candidates = aspectMatchingOrAll(choices, preferredAspect)

        fun option(preference: CameraResolutionPreference, size: CameraSizeCandidate) =
            CameraResolutionOption(preference = preference, size = size.toResolutionSize())

        val presets = CameraResolutionPreset.entries.mapNotNull { preset ->
            candidates
                .filter { min(it.width, it.height) == preset.shortEdge }
                .maxByOrNull { it.area }
                ?.let { option(CameraResolutionPreference.Preset(preset), it) }
        }

        return listOf(
            option(
                CameraResolutionPreference.Lowest,
                OutputSizeSelector.selectCandidate(candidates, preferredAspect, CameraResolutionPreference.Lowest),
            ),
        ) + presets + option(
            CameraResolutionPreference.Highest,
            OutputSizeSelector.selectCandidate(candidates, preferredAspect, CameraResolutionPreference.Highest),
        )
    }

    private fun CameraSizeCandidate.toResolutionSize(): CameraResolutionSize =
        CameraResolutionSize(width = width, height = height)
}
