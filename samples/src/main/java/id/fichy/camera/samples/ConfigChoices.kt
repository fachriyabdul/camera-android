package id.fichy.camera.samples

import id.fichy.camera.core.api.config.CameraAspectRatio
import id.fichy.camera.core.api.config.CameraResolutionPreference
import id.fichy.camera.core.api.config.CameraResolutionPreset
import id.fichy.camera.core.api.state.CameraLens

internal val lensChoices = listOf(
    "Back" to CameraLens.Back,
    "Front" to CameraLens.Front,
)

internal val previewChoices = listOf<Pair<String, CameraAspectRatio?>>(
    "Full Screen" to null,
    "3:4" to CameraAspectRatio.Ratio3x4,
    "9:16" to CameraAspectRatio.Ratio9x16,
)

internal val captureChoices = listOf<Pair<String, CameraAspectRatio?>>(
    "Ikut preview" to null,
    "3:4" to CameraAspectRatio.Ratio3x4,
    "9:16" to CameraAspectRatio.Ratio9x16,
)

internal val resolutionChoices = listOf<Pair<String, CameraResolutionPreference>>(
    "Auto" to CameraResolutionPreference.Auto,
    "Lowest" to CameraResolutionPreference.Lowest,
    "720p" to CameraResolutionPreference.Preset(CameraResolutionPreset.Hd720),
    "1080p" to CameraResolutionPreference.Preset(CameraResolutionPreset.Fhd1080),
    "4K" to CameraResolutionPreference.Preset(CameraResolutionPreset.Uhd4K),
    "Highest" to CameraResolutionPreference.Highest,
)

internal val analysisEdgeChoices = listOf(240, 480, 720, 1280).map { "$it px" to it }

internal inline fun <reified E : Enum<E>> enumChoices(): List<Pair<String, E>> =
    enumValues<E>().map { it.name to it }
