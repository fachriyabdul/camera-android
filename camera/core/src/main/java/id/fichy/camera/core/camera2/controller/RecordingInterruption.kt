package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.config.BackgroundRecordingMode
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.RecordingStopReason
import kotlinx.coroutines.launch

internal class RecordingInterruption(
    private val runtime: EngineRuntime,
) {
    suspend fun prepare(config: CameraConfig, previewSurface: CameraPreviewSurface): Boolean {
        val coordinator = runtime.activeGraph?.recordingCoordinator?.takeIf { it.recording } ?: return false
        val resume = coordinator.paused &&
            runtime.activeSurface == previewSurface &&
            runtime.requestedConfig == config
        if (!resume) coordinator.stopRecording(RecordingStopReason.SystemStopped, restorePreview = false)
        return resume
    }

    suspend fun interrupt(graph: Camera2EngineGraph, releasing: Boolean) {
        val coordinator = graph.recordingCoordinator
        if (!coordinator.recording) return
        val save = when (runtime.cameraConfig.backgroundRecording) {
            BackgroundRecordingMode.Discard -> {
                coordinator.cancelRecording(emitEvent = true, restorePreview = false)
                false
            }

            BackgroundRecordingMode.Save -> true
            BackgroundRecordingMode.Pause -> releasing || !coordinator.pauseRecording()
        }
        if (save) coordinator.stopRecording(RecordingStopReason.SystemStopped, restorePreview = false)
    }

    fun showPaused() {
        runtime.activeGraph?.recordingCoordinator?.takeIf { it.paused }?.progress()
            ?.let(runtime.stateStore::recordingPaused)
    }

    fun onLimitReached(graph: Camera2EngineGraph, reason: RecordingStopReason) {
        runtime.executionContext.scope.launch {
            runtime.operationGate.run {
                if (runtime.released || runtime.activeGraph !== graph || !graph.recordingCoordinator.recording) {
                    return@run
                }
                runtime.runAction {
                    runtime.onEngineThread {
                        graph.recordingCoordinator.stopRecording(reason)
                    }
                }
            }
        }
    }

    fun onDeviceLost(graph: Camera2EngineGraph) {
        runtime.executionContext.scope.launch {
            runtime.operationGate.run {
                val status = runtime.status
                if (runtime.released || runtime.activeGraph !== graph) return@run
                if (status == CameraEngineStatus.Idle || status is CameraEngineStatus.Failed) return@run
                runtime.onEngineThread {
                    interrupt(graph, releasing = false)
                    if (graph.recordingCoordinator.paused) {
                        graph.resources.closeCamera()
                    } else {
                        graph.resources.closeAll()
                    }
                    runtime.failure(CameraError.CameraUnavailable, terminal = true)
                    showPaused()
                }
            }
        }
    }
}
