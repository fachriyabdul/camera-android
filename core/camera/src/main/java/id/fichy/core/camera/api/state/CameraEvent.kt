package id.fichy.core.camera.api.state
import id.fichy.core.camera.api.media.CapturedMedia
import id.fichy.core.camera.api.result.CameraError

sealed interface CameraEvent {

    data class PhotoCaptured(
        val output: CapturedMedia,
    ) : CameraEvent

    data class RecordingSaved(
        val output: CapturedMedia,
        val reason: RecordingStopReason,
    ) : CameraEvent

    data object RecordingCanceled : CameraEvent

    data class Failure(
        val error: CameraError,
    ) : CameraEvent
}

sealed interface RecordingStopReason {
    data object UserStopped : RecordingStopReason
    data object MaxDurationReached : RecordingStopReason
    data object MaxFileSizeReached : RecordingStopReason
    data object SystemStopped : RecordingStopReason
}
