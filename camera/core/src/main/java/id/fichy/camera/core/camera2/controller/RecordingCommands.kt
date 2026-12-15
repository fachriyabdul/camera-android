package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.RecordingStopReason

internal class RecordingCommands(
    private val runtime: EngineRuntime,
) {
    suspend fun start(request: VideoRecordingRequest): CameraResult<Unit> =
        withGraph { graph ->
            graph.recordingCoordinator.startRecording(request = request, config = runtime.cameraConfig)
        }

    suspend fun stop(): CameraResult<CapturedMedia> =
        withGraph { graph -> graph.recordingCoordinator.stopRecording(RecordingStopReason.UserStopped) }

    suspend fun cancel(): CameraResult<Unit> =
        withGraph { graph -> graph.recordingCoordinator.cancelRecording(emitEvent = true) }

    private suspend fun <T> withGraph(
        block: suspend (Camera2EngineGraph) -> CameraResult<T>,
    ): CameraResult<T> =
        runtime.actionCommand {
            val graph = runtime.activeGraph ?: return@actionCommand runtime.failure(CameraError.CameraUnavailable)
            block(graph)
        }
}
