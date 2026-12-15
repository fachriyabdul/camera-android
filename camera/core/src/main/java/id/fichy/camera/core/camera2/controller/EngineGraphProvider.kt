package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.state.RecordingStopReason

internal class EngineGraphProvider(
    private val runtime: EngineRuntime,
    private val onTextureDestroyed: () -> Unit,
    private val onAnalysisFrame: (LumaFrame) -> Unit,
    private val onRecordingLimitReached: (Camera2EngineGraph, RecordingStopReason) -> Unit,
    private val onDeviceLost: (Camera2EngineGraph) -> Unit,
) {
    fun graphFor(surface: CameraPreviewSurface): Camera2EngineGraph {
        runtime.activeGraph?.takeIf { runtime.activeSurface == surface }?.let { return it }

        runtime.activeGraph?.textureViewController?.clearListener()
        runtime.activeGraph?.resources?.closeAll()

        lateinit var graph: Camera2EngineGraph
        graph = Camera2EngineGraph(
            context = runtime.context,
            outputStore = runtime.outputStore,
            previewSurface = surface,
            deviceDegreesProvider = { runtime.deviceOrientation.degrees },
            executionContext = runtime.executionContext,
            stateStore = runtime.stateStore,
            cameraConfigProvider = { runtime.cameraConfig },
            onTextureDestroyed = onTextureDestroyed,
            onAnalysisFrame = onAnalysisFrame,
            onRecordingLimitReached = { reason -> onRecordingLimitReached(graph, reason) },
            onDeviceLost = { onDeviceLost(graph) },
        )
        runtime.activeGraph = graph
        runtime.activeSurface = surface
        return graph
    }
}
