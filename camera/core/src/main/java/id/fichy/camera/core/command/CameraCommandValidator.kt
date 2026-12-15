package id.fichy.camera.core.command

import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.state.CameraEngineStatus

internal object CameraCommandValidator {

    fun firstOf(vararg errors: CameraError?): CameraError? = errors.firstOrNull { it != null }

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
