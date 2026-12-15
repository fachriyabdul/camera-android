package id.fichy.camera.compose

import id.fichy.camera.core.api.result.CameraError

sealed interface CameraPreviewStatus {
    data object WaitingPermission : CameraPreviewStatus
    data object PermissionDenied : CameraPreviewStatus
    data object Starting : CameraPreviewStatus
    data object Previewing : CameraPreviewStatus

    data class Error(
        val error: CameraError,
    ) : CameraPreviewStatus
}
