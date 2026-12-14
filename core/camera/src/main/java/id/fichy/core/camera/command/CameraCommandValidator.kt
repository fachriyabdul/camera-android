package id.fichy.core.camera.command

import id.fichy.core.camera.api.result.CameraError
import id.fichy.core.camera.api.state.CameraEngineStatus

internal object CameraCommandValidator {

    fun available(released: Boolean): CameraError? =
        if (released) CameraError.CameraUnavailable else null

    fun notRecording(recording: Boolean): CameraError? =
        if (recording) CameraError.AlreadyRecording else null

    fun lensAvailable(cameraId: String?): CameraError? =
        if (cameraId == null) CameraError.LensUnavailable else null

    fun previewing(status: CameraEngineStatus): CameraError? =
        if (status is CameraEngineStatus.Previewing) null else CameraError.PreviewUnavailable

    fun paused(status: CameraEngineStatus): CameraError? =
        if (status is CameraEngineStatus.Paused) null else CameraError.PreviewUnavailable

    fun sessionAvailable(available: Boolean): CameraError? =
        if (available) null else CameraError.PreviewUnavailable
}
