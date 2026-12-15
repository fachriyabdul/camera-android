package id.fichy.camera.core.camera2.controller

import android.content.Context
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.camera2.device.DeviceOrientationTracker
import id.fichy.camera.core.command.CameraCommandValidator
import id.fichy.camera.core.command.SerialCameraCommandRunner
import id.fichy.camera.core.concurrency.CameraThreadContext
import id.fichy.camera.core.state.CameraStateStore
import kotlinx.coroutines.withContext

internal class EngineRuntime(
    val context: Context,
    val outputStore: CameraOutputStore,
) {
    val executionContext = CameraThreadContext(context)
    val operationGate = SerialCameraCommandRunner()
    val stateStore = CameraStateStore()
    val deviceOrientation by lazy { DeviceOrientationTracker(context) }

    var activeGraph: Camera2EngineGraph? = null
    var activeSurface: CameraPreviewSurface? = null
    var cameraConfig = CameraConfig()
    var requestedConfig: CameraConfig? = null
    var released = false

    val status: CameraEngineStatus
        get() = stateStore.state.value.status

    suspend fun <T> command(block: suspend () -> CameraResult<T>): CameraResult<T> =
        operationGate.run {
            releasedFailure()?.let { return@run it }
            block()
        }

    suspend fun <T> actionCommand(block: suspend () -> CameraResult<T>): CameraResult<T> =
        command {
            runAction {
                onEngineThread(block)
            }
        }

    suspend fun <T> onEngineThread(block: suspend () -> T): T =
        withContext(executionContext.dispatcher) { block() }

    suspend fun failure(
        error: CameraError,
        terminal: Boolean = false,
    ): CameraResult.Failure {
        stateStore.failure(error, terminal)
        return CameraResult.Failure(error)
    }

    private fun releasedFailure(): CameraResult.Failure? =
        CameraCommandValidator.available(released)?.let { error ->
            CameraResult.Failure(error)
        }

    suspend fun <T> runAction(
        block: suspend () -> CameraResult<T>,
    ): CameraResult<T> {
        stateStore.actionStarted()
        return try {
            block()
        } finally {
            stateStore.actionFinished()
        }
    }
}
