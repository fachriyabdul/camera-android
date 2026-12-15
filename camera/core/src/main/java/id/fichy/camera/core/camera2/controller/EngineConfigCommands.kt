package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.command.CameraCommandValidator

internal class EngineConfigCommands(
    private val runtime: EngineRuntime,
) {
    suspend fun switchLens(): CameraResult<CameraLens> {
        val graph = runtime.activeGraph ?: return runtime.failure(CameraError.CameraUnavailable)
        val lenses = graph.lensRegistry.availableLenses()
        val nextLens = when (runtime.cameraConfig.lens) {
            CameraLens.Back -> CameraLens.Front.takeIf { it in lenses }
            CameraLens.Front -> CameraLens.Back.takeIf { it in lenses }
        } ?: return runtime.failure(CameraError.LensUnavailable)

        return when (val result = setLens(nextLens)) {
            is CameraResult.Success -> CameraResult.Success(nextLens)
            is CameraResult.Failure -> result
        }
    }

    suspend fun setLens(lens: CameraLens): CameraResult<Unit> =
        runtime.actionCommand {
            val graph = runtime.activeGraph ?: run {
                runtime.cameraConfig = runtime.cameraConfig.copy(lens = lens)
                runtime.stateStore.lensChanged(lens, emptySet())
                return@actionCommand CameraResult.Success(Unit)
            }

            editableFailure(graph)?.let { return@actionCommand it }
            CameraCommandValidator.lensAvailable(graph.lensRegistry.idFor(lens))?.let { error ->
                return@actionCommand runtime.failure(error)
            }

            runtime.cameraConfig = runtime.cameraConfig.copy(lens = lens)
            runtime.stateStore.lensChanged(lens, graph.lensRegistry.availableLenses())
            reopenUnlessIdle(graph)
        }

    suspend fun updateStreamConfig(config: CameraStreamConfig): CameraResult<Unit> =
        runtime.actionCommand {
            val graph = runtime.activeGraph
            if (graph == null) {
                runtime.cameraConfig = runtime.cameraConfig.copy(streamConfig = config)
                runtime.stateStore.streamConfigChanged(config)
                return@actionCommand CameraResult.Success(Unit)
            }

            editableFailure(graph)?.let { return@actionCommand it }

            runtime.cameraConfig = runtime.cameraConfig.copy(streamConfig = config)
            runtime.stateStore.streamConfigChanged(config)
            reopenUnlessIdle(graph)
        }

    private suspend fun editableFailure(graph: Camera2EngineGraph): CameraResult.Failure? {
        CameraCommandValidator.notRecording(graph.recordingCoordinator.recording)?.let { error ->
            return runtime.failure(error)
        }
        if (runtime.status != CameraEngineStatus.Idle) {
            CameraCommandValidator.previewing(runtime.status)?.let { error ->
                return runtime.failure(error)
            }
        }
        return null
    }

    private suspend fun reopenUnlessIdle(graph: Camera2EngineGraph): CameraResult<Unit> {
        if (runtime.status == CameraEngineStatus.Idle) return CameraResult.Success(Unit)
        runtime.stateStore.starting(runtime.cameraConfig, graph.lensRegistry.availableLenses())
        return graph.previewStarter.open(runtime.cameraConfig)
    }
}
