package id.fichy.camera.core.api.state
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.result.CameraError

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
