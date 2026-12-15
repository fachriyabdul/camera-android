package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineStatus

internal class ViewfinderCommands(
    private val runtime: EngineRuntime,
) {
    suspend fun setZoom(ratio: Float): CameraResult<Unit> =
        whenViewfinderActive { graph ->
            graph.previewSession.applyZoom(ratio).also { result ->
                if (result is CameraResult.Success) runtime.stateStore.zoomChanged(graph.resources.zoomRatio)
            }
        }

    suspend fun focusAt(x: Float, y: Float): CameraResult<Unit> =
        whenViewfinderActive { graph -> graph.focus.focusAt(x, y) }

    suspend fun lockFocus(): CameraResult<Unit> =
        whenViewfinderActive { graph -> graph.focus.lock() }

    suspend fun unlockFocus(): CameraResult<Unit> =
        whenViewfinderActive { graph -> graph.focus.unlock() }

    private suspend fun whenViewfinderActive(
        block: suspend (Camera2EngineGraph) -> CameraResult<Unit>,
    ): CameraResult<Unit> =
        runtime.command {
            runtime.onEngineThread {
                val graph = runtime.activeGraph
                    ?: return@onEngineThread CameraResult.Failure(CameraError.CameraUnavailable)
                val status = runtime.status
                if (status != CameraEngineStatus.Previewing && status != CameraEngineStatus.Recording) {
                    return@onEngineThread CameraResult.Failure(CameraError.PreviewUnavailable)
                }
                block(graph)
            }
        }
}
