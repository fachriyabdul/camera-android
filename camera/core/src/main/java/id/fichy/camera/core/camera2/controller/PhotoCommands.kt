package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.command.CameraCommandValidator

internal class PhotoCommands(
    private val runtime: EngineRuntime,
) {
    suspend fun capture(request: PhotoCaptureRequest): CameraResult<CapturedMedia> =
        runtime.actionCommand {
            val graph = runtime.activeGraph ?: return@actionCommand runtime.failure(CameraError.CameraUnavailable)
            CameraCommandValidator.firstOf(
                CameraCommandValidator.notRecording(graph.recordingCoordinator.recording),
                CameraCommandValidator.previewing(runtime.status),
            )?.let { return@actionCommand runtime.failure(it) }

            val device = graph.resources.cameraDevice
                ?: return@actionCommand runtime.failure(CameraError.CameraUnavailable)
            CameraCommandValidator.sessionAvailable(graph.resources.session != null)?.let { error ->
                return@actionCommand runtime.failure(error)
            }

            graph.photoCapture.capture(request = request, device = device)
        }
}
