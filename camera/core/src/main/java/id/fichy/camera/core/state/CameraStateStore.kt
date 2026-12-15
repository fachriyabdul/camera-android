package id.fichy.camera.core.state

import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.state.CameraEvent
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.CameraResolvedStreamSizes
import id.fichy.camera.core.api.state.CameraEngineState
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.state.RecordingProgress
import id.fichy.camera.core.api.state.RecordingStopReason
import id.fichy.camera.core.api.media.VideoRecordingRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class CameraStateStore {

    private val _state = MutableStateFlow(CameraEngineState())
    val state: StateFlow<CameraEngineState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<CameraEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<CameraEvent> = _events.asSharedFlow()

    fun starting(
        config: CameraConfig,
        availableLenses: Set<CameraLens>,
    ) {
        _state.value = CameraEngineState(
            status = CameraEngineStatus.Starting,
            lens = config.lens,
            availableLenses = availableLenses,
            streamConfig = config.streamConfig,
        )
    }

    fun stopping() {
        _state.update { current ->
            current.copy(status = CameraEngineStatus.Stopping)
        }
    }

    fun idle(
        config: CameraConfig,
        availableLenses: Set<CameraLens>,
    ) {
        _state.value = CameraEngineState(
            status = CameraEngineStatus.Idle,
            lens = config.lens,
            availableLenses = availableLenses,
            streamConfig = config.streamConfig,
        )
    }

    fun lensChanged(
        lens: CameraLens,
        availableLenses: Set<CameraLens>,
    ) {
        _state.update { current ->
            current.copy(
                lens = lens,
                availableLenses = availableLenses,
                error = null,
            )
        }
    }

    fun actionStarted() {
        _state.update { current ->
            current.copy(
                actionInProgress = true,
                error = null,
            )
        }
    }

    fun actionFinished() {
        _state.update { current ->
            current.copy(actionInProgress = false)
        }
    }

    fun streamConfigChanged(config: CameraStreamConfig) {
        _state.update { current ->
            current.copy(
                streamConfig = config,
                error = null,
            )
        }
    }

    fun previewing(
        config: CameraConfig,
        availableLenses: Set<CameraLens>,
        resolvedStreamSizes: CameraResolvedStreamSizes = CameraResolvedStreamSizes(),
        maxZoomRatio: Float = 1f,
        zoomRatio: Float = 1f,
    ) {
        _state.update { current ->
            current.copy(
                status = CameraEngineStatus.Previewing,
                lens = config.lens,
                availableLenses = availableLenses,
                streamConfig = config.streamConfig,
                resolvedStreamSizes = resolvedStreamSizes,
                maxZoomRatio = maxZoomRatio,
                zoomRatio = zoomRatio,
                recording = null,
                error = null,
            )
        }
    }

    fun focusChanged(focus: FocusState) {
        _state.update { current -> current.copy(focus = focus) }
    }

    fun zoomChanged(ratio: Float) {
        _state.update { current -> current.copy(zoomRatio = ratio) }
    }

    fun paused() {
        _state.update { current ->
            current.copy(
                status = CameraEngineStatus.Paused,
                recording = null,
                error = null,
            )
        }
    }

    fun photoCaptureStarted() {
        _state.update { current ->
            current.copy(status = CameraEngineStatus.CapturingPhoto, error = null)
        }
    }

    suspend fun photoCaptured(output: CapturedMedia) {
        _state.update { current ->
            current.copy(status = CameraEngineStatus.Previewing, error = null)
        }
        _events.emit(CameraEvent.PhotoCaptured(output))
    }

    fun recordingStarted(request: VideoRecordingRequest) {
        _state.update { current ->
            current.copy(
                status = CameraEngineStatus.Recording,
                recording = RecordingProgress(
                    displayName = request.displayName,
                    maxDurationMs = request.maxDurationMs,
                    maxFileSizeKb = request.maxFileSizeKb,
                ),
                error = null,
            )
        }
    }

    fun recordingPaused(progress: RecordingProgress) {
        _state.update { current ->
            current.copy(recording = progress.copy(isPaused = true))
        }
    }

    fun recordingResumed(progress: RecordingProgress) {
        _state.update { current ->
            current.copy(
                status = CameraEngineStatus.Recording,
                recording = progress.copy(isPaused = false),
                error = null,
            )
        }
    }

    fun recordingElapsed(elapsedDurationMs: Long) {
        _state.update { current ->
            current.copy(
                recording = current.recording?.copy(
                    elapsedDurationMs = elapsedDurationMs,
                ),
            )
        }
    }

    suspend fun recordingSaved(
        output: CapturedMedia,
        reason: RecordingStopReason,
    ) {
        _state.update { current ->
            current.copy(
                status = current.statusAfterRecording(),
                recording = null,
                error = null,
            )
        }
        _events.emit(CameraEvent.RecordingSaved(output, reason))
    }

    suspend fun recordingCanceled(
        emitEvent: Boolean = true,
    ) {
        _state.update { current ->
            current.copy(
                status = current.statusAfterRecording(),
                recording = null,
                error = null,
            )
        }
        if (emitEvent) {
            _events.emit(CameraEvent.RecordingCanceled)
        }
    }

    suspend fun recordingFailed(error: CameraError) {
        _state.update { current ->
            current.copy(
                status = current.statusAfterRecording(),
                recording = null,
                error = error,
            )
        }
        _events.emit(CameraEvent.Failure(error))
    }

    suspend fun failure(
        error: CameraError,
        terminal: Boolean = false,
    ) {
        _state.update { current ->
            current.copy(
                status = when {
                    terminal -> CameraEngineStatus.Failed(error)
                    current.status == CameraEngineStatus.CapturingPhoto -> CameraEngineStatus.Previewing
                    else -> current.status
                },
                focus = if (terminal) FocusState.Idle else current.focus,
                error = error,
            )
        }
        _events.emit(CameraEvent.Failure(error))
    }

    private fun CameraEngineState.statusAfterRecording(): CameraEngineStatus =
        if (status == CameraEngineStatus.Recording) CameraEngineStatus.Previewing else status
}
