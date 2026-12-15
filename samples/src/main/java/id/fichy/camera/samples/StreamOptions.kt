package id.fichy.camera.samples

import androidx.compose.runtime.Composable
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.api.config.PreviewScaleMode

@Composable
internal fun StreamOptions(
    config: CameraConfig,
    onChange: (CameraConfig) -> Unit,
) {
    val stream = config.streamConfig

    ChoiceOption("Lensa", lensChoices, { config.lens == it }) { onChange(config.copy(lens = it)) }
    ChoiceOption("Skala preview", enumChoices<PreviewScaleMode>(), { stream.previewScaleMode == it }) {
        onChange(config.copy(streamConfig = stream.copy(previewScaleMode = it)))
    }
    ChoiceOption("Preview", previewChoices, { stream.previewAspectRatio == it }) {
        onChange(config.copy(streamConfig = stream.copy(previewAspectRatio = it)))
    }
    ChoiceOption("Hasil foto & video", captureChoices, { stream.photoAspectRatio == it }) {
        onChange(config.copy(streamConfig = stream.copy(photoAspectRatio = it, videoAspectRatio = it)))
    }
    ChoiceOption("Mode crop", enumChoices<CropMode>(), { stream.cropMode == it }) {
        onChange(config.copy(streamConfig = stream.copy(cropMode = it)))
    }
    ChoiceOption("Resolusi foto", resolutionChoices, { stream.photoResolution == it }) {
        onChange(config.copy(streamConfig = stream.copy(photoResolution = it)))
    }
    ChoiceOption("Resolusi video", resolutionChoices, { stream.videoResolution == it }) {
        onChange(config.copy(streamConfig = stream.copy(videoResolution = it)))
    }
}
