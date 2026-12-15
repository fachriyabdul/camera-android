package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.error.toCameraError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class PreviewLifecycle(
    private val runtime: EngineRuntime,
    private val graphs: EngineGraphProvider,
    private val interruption: RecordingInterruption,
) {
    suspend fun start(
        config: CameraConfig,
        previewSurface: CameraPreviewSurface,
    ): CameraResult<Unit> =
        runtime.command {
            val resume = runtime.onEngineThread { interruption.prepare(config, previewSurface) }
            runtime.requestedConfig = config
            if (!resume) runtime.cameraConfig = config
            val graph = runtime.onEngineThread { graphs.graphFor(previewSurface) }
            runtime.stateStore.starting(runtime.cameraConfig, graph.lensRegistry.availableLenses())

            runtime.onEngineThread {
                runtime.deviceOrientation.enable()
                val result = graph.previewStarter.open(runtime.cameraConfig)
                if (resume) {
                    if (result is CameraResult.Success) {
                        graph.recordingCoordinator.resumeRecording()
                    } else {
                        interruption.showPaused()
                    }
                }
                result
            }
        }

    suspend fun stop(): CameraResult<Unit> =
        withContext(NonCancellable) {
            runtime.operationGate.run {
                if (runtime.released) return@run CameraResult.Success(Unit)

                runtime.onEngineThread {
                    val lenses = runtime.activeGraph?.lensRegistry?.availableLenses().orEmpty()
                    teardown(releasing = false)
                    runtime.stateStore.idle(runtime.cameraConfig, lenses)
                    interruption.showPaused()
                    CameraResult.Success(Unit)
                }
            }
        }

    suspend fun release(): CameraResult<Unit> =
        withContext(NonCancellable) {
            runtime.operationGate.run {
                if (runtime.released) return@run CameraResult.Success(Unit)

                runtime.released = true
                val result = try {
                    runtime.onEngineThread {
                        val lenses = runtime.activeGraph?.lensRegistry?.availableLenses().orEmpty()
                        teardown(releasing = true)
                        runtime.stateStore.idle(runtime.cameraConfig, lenses)
                        CameraResult.Success(Unit)
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    CameraResult.Failure(t.toCameraError(CameraError.CameraUnavailable))
                }

                runtime.executionContext.shutdown()
                result
            }
        }

    private suspend fun teardown(releasing: Boolean) {
        val graph = runtime.activeGraph ?: return

        runtime.stateStore.stopping()
        graph.textureViewController.clearListener()
        runtime.deviceOrientation.disable()

        interruption.interrupt(graph, releasing)
        if (graph.recordingCoordinator.paused) {
            graph.resources.closeCamera()
            return
        }

        graph.resources.closeAll()
        graph.recordingCoordinator.resetRecording()
        runtime.activeGraph = null
        runtime.activeSurface = null
    }
}
