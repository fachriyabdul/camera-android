package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.command.CameraCommandValidator

internal class PreviewPlayback(
    private val runtime: EngineRuntime,
) {
    suspend fun pause(): CameraResult<Unit> =
        runtime.actionCommand {
            val graph = runtime.activeGraph ?: return@actionCommand runtime.failure(CameraError.CameraUnavailable)
            CameraCommandValidator.firstOf(
                CameraCommandValidator.notRecording(graph.recordingCoordinator.recording),
                CameraCommandValidator.previewing(runtime.status),
                CameraCommandValidator.sessionAvailable(graph.resources.session != null),
            )?.let { return@actionCommand runtime.failure(it) }

            when (val result = graph.previewSession.pauseRepeatingPreview()) {
                is CameraResult.Success -> {
                    runtime.stateStore.paused()
                    CameraResult.Success(Unit)
                }

                is CameraResult.Failure -> runtime.failure(result.error)
            }
        }

    suspend fun resume(): CameraResult<Unit> =
        runtime.actionCommand {
            val graph = runtime.activeGraph ?: return@actionCommand runtime.failure(CameraError.CameraUnavailable)
            CameraCommandValidator.firstOf(
                CameraCommandValidator.paused(runtime.status),
                CameraCommandValidator.sessionAvailable(graph.resources.session != null),
            )?.let { return@actionCommand runtime.failure(it) }

            when (val result = graph.previewSession.resumeRepeatingPreview()) {
                is CameraResult.Success -> {
                    runtime.stateStore.previewing(
                        config = runtime.cameraConfig,
                        availableLenses = graph.lensRegistry.availableLenses(),
                        resolvedStreamSizes = graph.resources.resolvedStreamSizes(),
                        maxZoomRatio = graph.resources.maxZoomRatio,
                        zoomRatio = graph.resources.zoomRatio,
                    )
                    CameraResult.Success(Unit)
                }

                is CameraResult.Failure -> runtime.failure(result.error)
            }
        }
}
