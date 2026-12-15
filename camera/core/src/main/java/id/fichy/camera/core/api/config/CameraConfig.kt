package id.fichy.camera.core.api.config
import id.fichy.camera.core.api.state.CameraLens

data class CameraConfig(
    val lens: CameraLens = CameraLens.Back,
    val streamConfig: CameraStreamConfig = CameraStreamConfig(),
    val audioMode: RecordingAudioMode = RecordingAudioMode.Disabled,
    val analysis: FrameAnalysisConfig? = null,
    val backgroundRecording: BackgroundRecordingMode = BackgroundRecordingMode.Discard,
    val outputRotation: OutputRotationMode = OutputRotationMode.Auto,
)

enum class OutputRotationMode {
    Auto,
    Portrait,
    Landscape,
}

enum class BackgroundRecordingMode {
    Discard,
    Save,
    Pause,
}

enum class RecordingAudioMode {
    Disabled,
    Enabled,
}

enum class PreviewScaleMode {
    Cover,
    Fit,
}

data class CameraStreamConfig(
    val previewAspectRatio: CameraAspectRatio? = null,
    val photoAspectRatio: CameraAspectRatio? = null,
    val videoAspectRatio: CameraAspectRatio? = null,
    val previewScaleMode: PreviewScaleMode = PreviewScaleMode.Cover,
    val photoResolution: CameraResolutionPreference = CameraResolutionPreference.Auto,
    val videoResolution: CameraResolutionPreference = CameraResolutionPreference.Auto,
    val cropMode: CropMode = CropMode.None,
)

enum class CropMode {
    None,
    ToPreview,
}
