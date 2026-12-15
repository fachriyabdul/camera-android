package id.fichy.camera.core.api.result

sealed interface CameraError {

    data object PermissionDenied : CameraError

    data object CameraUnavailable : CameraError

    data object LensUnavailable : CameraError

    data object PreviewUnavailable : CameraError

    data object InvalidConfig : CameraError

    data object StorageUnavailable : CameraError

    data object FileWriteFailed : CameraError

    data object CaptureFailed : CameraError

    data object RecordingStartFailed : CameraError

    data object RecordingStopFailed : CameraError

    data object AlreadyRecording : CameraError

    data object NotRecording : CameraError

    data object MicrophoneUnavailable : CameraError

    data object FocusUnavailable : CameraError

    data class Unknown(
        val cause: Throwable? = null,
    ) : CameraError
}
