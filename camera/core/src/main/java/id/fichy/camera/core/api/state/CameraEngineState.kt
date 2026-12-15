package id.fichy.camera.core.api.state
import id.fichy.camera.core.api.config.CameraResolvedStreamSizes
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.result.CameraError

data class CameraEngineState(
    val status: CameraEngineStatus = CameraEngineStatus.Idle,
    val lens: CameraLens = CameraLens.Back,
    val availableLenses: Set<CameraLens> = emptySet(),
    val streamConfig: CameraStreamConfig = CameraStreamConfig(),
    val resolvedStreamSizes: CameraResolvedStreamSizes = CameraResolvedStreamSizes(),
    val zoomRatio: Float = 1f,
    val focus: FocusState = FocusState.Idle,
    val maxZoomRatio: Float = 1f,
    val recording: RecordingProgress? = null,
    val actionInProgress: Boolean = false,
    val error: CameraError? = null,
) {
    val isStarted: Boolean
        get() = status != CameraEngineStatus.Idle

    val isPaused: Boolean
        get() = status is CameraEngineStatus.Paused

    val isRecording: Boolean
        get() = recording != null

    val canCapturePhoto: Boolean
        get() = status is CameraEngineStatus.Previewing && !actionInProgress

    val canStartRecording: Boolean
        get() = status is CameraEngineStatus.Previewing && recording == null && !actionInProgress

    val canStopRecording: Boolean
        get() = recording != null && !actionInProgress

    val canSwitchLens: Boolean
        get() = status is CameraEngineStatus.Previewing &&
            availableLenses.size > 1 &&
            !actionInProgress
}

sealed interface CameraEngineStatus {
    data object Idle : CameraEngineStatus
    data object Starting : CameraEngineStatus
    data object Previewing : CameraEngineStatus
    data object Paused : CameraEngineStatus
    data object CapturingPhoto : CameraEngineStatus
    data object Recording : CameraEngineStatus
    data object Stopping : CameraEngineStatus

    data class Failed(
        val error: CameraError,
    ) : CameraEngineStatus
}

sealed interface CameraLens {
    data object Front : CameraLens
    data object Back : CameraLens
}

data class RecordingProgress(
    val displayName: String,
    val elapsedDurationMs: Long = 0L,
    val maxDurationMs: Long? = null,
    val maxFileSizeKb: Long? = null,
    val isPaused: Boolean = false,
)
