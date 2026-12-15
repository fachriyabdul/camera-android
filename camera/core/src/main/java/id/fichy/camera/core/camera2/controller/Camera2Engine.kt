package id.fichy.camera.core.camera2.controller

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.config.CameraAspectRatio
import id.fichy.camera.core.api.config.BackgroundRecordingMode
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.camera2.device.DeviceOrientationTracker
import id.fichy.camera.core.api.config.CameraResolutionCapabilities
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineState
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.CameraEvent
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.api.state.RecordingStopReason
import id.fichy.camera.core.command.CameraCommandValidator
import id.fichy.camera.core.command.SerialCameraCommandRunner
import id.fichy.camera.core.camera2.device.CameraLensResolver
import id.fichy.camera.core.concurrency.CameraThreadContext
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.sizing.CameraStreamSizeSelector
import id.fichy.camera.core.sizing.toOutputAspectRatio
import id.fichy.camera.core.state.CameraStateStore
import id.fichy.camera.core.api.storage.CameraOutputStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class Camera2Engine(
    private val context: Context,
    private val outputStore: CameraOutputStore,
) : CameraEngine {

    private val executionContext = CameraThreadContext(context)
    private val operationGate = SerialCameraCommandRunner()
    private val stateMachine = CameraStateStore()
    private val cameraManager by lazy {
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    }
    private val lensResolver by lazy { CameraLensResolver(cameraManager) }

    private var activeGraph: Camera2EngineGraph? = null
    private var activeSurface: CameraPreviewSurface? = null
    private var cameraConfig = CameraConfig()
    private var requestedConfig: CameraConfig? = null
    private val deviceOrientation by lazy { DeviceOrientationTracker(context) }
    private var released = false

    override val state: StateFlow<CameraEngineState> = stateMachine.state
    override val events: SharedFlow<CameraEvent> = stateMachine.events

    private val analysisFrameFlow = MutableSharedFlow<LumaFrame>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val analysisFrames: Flow<LumaFrame> = analysisFrameFlow

    override suspend fun startPreview(
        config: CameraConfig,
        previewSurface: CameraPreviewSurface,
    ): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            val resume = withContext(executionContext.dispatcher) {
                prepareInterruptedRecording(config, previewSurface)
            }
            requestedConfig = config
            if (!resume) cameraConfig = config
            val graph = withContext(executionContext.dispatcher) {
                graphFor(previewSurface)
            }
            stateMachine.starting(cameraConfig, graph.lensRegistry.availableLenses())

            withContext(executionContext.dispatcher) {
                deviceOrientation.enable()
                val result = graph.previewStarter.open(cameraConfig)
                if (resume) {
                    if (result is CameraResult.Success) {
                        graph.recordingCoordinator.resumeRecording()
                    } else {
                        showPausedRecording()
                    }
                }
                result
            }
        }

    override suspend fun stopPreview(): CameraResult<Unit> =
        withContext(NonCancellable) {
            operationGate.run {
                if (released) return@run CameraResult.Success(Unit)

                withContext(executionContext.dispatcher) {
                    val lenses = activeGraph?.lensRegistry?.availableLenses().orEmpty()
                    stopInternal(releasing = false)
                    stateMachine.idle(cameraConfig, lenses)
                    showPausedRecording()
                    CameraResult.Success(Unit)
                }
            }
        }

    override suspend fun pausePreview(): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                    val graph = activeGraph ?: return@withContext failure(CameraError.CameraUnavailable)
                    CameraCommandValidator.notRecording(graph.recordingCoordinator.recording)?.let { error ->
                        return@withContext failure(error)
                    }
                    CameraCommandValidator.previewing(stateMachine.state.value.status)?.let { error ->
                        return@withContext failure(error)
                    }
                    CameraCommandValidator.sessionAvailable(graph.resources.session != null)?.let { error ->
                        return@withContext failure(error)
                    }

                    when (val result = graph.previewSession.pauseRepeatingPreview()) {
                        is CameraResult.Success -> {
                            stateMachine.paused()
                            CameraResult.Success(Unit)
                        }

                        is CameraResult.Failure -> failure(result.error)
                    }
                }
            }
        }

    override suspend fun resumePreview(): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                    val graph = activeGraph ?: return@withContext failure(CameraError.CameraUnavailable)
                    CameraCommandValidator.paused(stateMachine.state.value.status)?.let { error ->
                        return@withContext failure(error)
                    }
                    CameraCommandValidator.sessionAvailable(graph.resources.session != null)?.let { error ->
                        return@withContext failure(error)
                    }

                    when (val result = graph.previewSession.resumeRepeatingPreview()) {
                        is CameraResult.Success -> {
                            stateMachine.previewing(
                                config = cameraConfig,
                                availableLenses = graph.lensRegistry.availableLenses(),
                                resolvedStreamSizes = graph.resources.resolvedStreamSizes(),
                                maxZoomRatio = graph.resources.maxZoomRatio,
                                zoomRatio = graph.resources.zoomRatio,
                            )
                            CameraResult.Success(Unit)
                        }

                        is CameraResult.Failure -> failure(result.error)
                    }
                }
            }
        }

    override suspend fun switchLens(): CameraResult<CameraLens> {
        val graph = activeGraph ?: return failure(CameraError.CameraUnavailable)
        val lenses = graph.lensRegistry.availableLenses()
        val nextLens = when (cameraConfig.lens) {
            CameraLens.Back -> CameraLens.Front.takeIf { it in lenses }
            CameraLens.Front -> CameraLens.Back.takeIf { it in lenses }
        } ?: return failure(CameraError.LensUnavailable)

        return when (val result = setLens(nextLens)) {
            is CameraResult.Success -> CameraResult.Success(nextLens)
            is CameraResult.Failure -> result
        }
    }

    override suspend fun setLens(lens: CameraLens): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                val graph = activeGraph ?: run {
                    cameraConfig = cameraConfig.copy(lens = lens)
                    stateMachine.lensChanged(lens, emptySet())
                    return@withContext CameraResult.Success(Unit)
                }

                CameraCommandValidator.notRecording(graph.recordingCoordinator.recording)?.let { error ->
                    return@withContext failure(error)
                }
                if (stateMachine.state.value.status != CameraEngineStatus.Idle) {
                    CameraCommandValidator.previewing(stateMachine.state.value.status)?.let { error ->
                        return@withContext failure(error)
                    }
                }
                CameraCommandValidator.lensAvailable(graph.lensRegistry.idFor(lens))?.let { error ->
                    return@withContext failure(error)
                }

                cameraConfig = cameraConfig.copy(lens = lens)
                stateMachine.lensChanged(lens, graph.lensRegistry.availableLenses())

                if (stateMachine.state.value.status == CameraEngineStatus.Idle) {
                    CameraResult.Success(Unit)
                } else {
                    stateMachine.starting(cameraConfig, graph.lensRegistry.availableLenses())
                    graph.previewStarter.open(cameraConfig)
                }
                }
            }
        }

    override suspend fun updateStreamConfig(config: CameraStreamConfig): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                val graph = activeGraph
                if (graph == null) {
                    cameraConfig = cameraConfig.copy(streamConfig = config)
                    stateMachine.streamConfigChanged(config)
                    return@withContext CameraResult.Success(Unit)
                }

                CameraCommandValidator.notRecording(graph.recordingCoordinator.recording)?.let { error ->
                    return@withContext failure(error)
                }
                if (stateMachine.state.value.status != CameraEngineStatus.Idle) {
                    CameraCommandValidator.previewing(stateMachine.state.value.status)?.let { error ->
                        return@withContext failure(error)
                    }
                }

                cameraConfig = cameraConfig.copy(streamConfig = config)
                stateMachine.streamConfigChanged(config)

                if (stateMachine.state.value.status == CameraEngineStatus.Idle) {
                    CameraResult.Success(Unit)
                } else {
                    stateMachine.starting(cameraConfig, graph.lensRegistry.availableLenses())
                    graph.previewStarter.open(cameraConfig)
                }
                }
            }
        }

    override suspend fun setZoom(ratio: Float): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            withContext(executionContext.dispatcher) {
                val graph = activeGraph
                    ?: return@withContext CameraResult.Failure(CameraError.CameraUnavailable)
                val status = stateMachine.state.value.status
                if (status != CameraEngineStatus.Previewing && status != CameraEngineStatus.Recording) {
                    return@withContext CameraResult.Failure(CameraError.PreviewUnavailable)
                }
                graph.previewSession.applyZoom(ratio).also { result ->
                    if (result is CameraResult.Success) stateMachine.zoomChanged(graph.resources.zoomRatio)
                }
            }
        }

    override suspend fun focusAt(x: Float, y: Float): CameraResult<Unit> =
        focusCommand { graph -> graph.focus.focusAt(x, y) }

    override suspend fun lockFocus(): CameraResult<Unit> =
        focusCommand { graph -> graph.focus.lock() }

    override suspend fun unlockFocus(): CameraResult<Unit> =
        focusCommand { graph -> graph.focus.unlock() }

    private suspend fun focusCommand(
        block: suspend (Camera2EngineGraph) -> CameraResult<Unit>,
    ): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            withContext(executionContext.dispatcher) {
                val graph = activeGraph
                    ?: return@withContext CameraResult.Failure(CameraError.CameraUnavailable)
                val status = stateMachine.state.value.status
                if (status != CameraEngineStatus.Previewing && status != CameraEngineStatus.Recording) {
                    return@withContext CameraResult.Failure(CameraError.PreviewUnavailable)
                }
                block(graph)
            }
        }

    override suspend fun getResolutionCapabilities(
        lens: CameraLens,
        streamConfig: CameraStreamConfig,
    ): CameraResult<CameraResolutionCapabilities> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            withContext(executionContext.dispatcher) {
                try {
                    val id = lensResolver.idFor(lens)
                        ?: return@withContext CameraResult.Failure(CameraError.LensUnavailable)
                    val characteristics = lensResolver.characteristics(id)
                    val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                        ?: return@withContext CameraResult.Failure(CameraError.CameraUnavailable)
                    CameraResult.Success(
                        CameraStreamSizeSelector.resolutionCapabilities(
                            map = map,
                            photoAspect = streamConfig.photoAspectRatio?.toOutputAspectRatio()
                                ?: CameraAspectRatio.Ratio3x4.toOutputAspectRatio(),
                            videoAspect = streamConfig.videoAspectRatio?.toOutputAspectRatio()
                                ?: CameraAspectRatio.Ratio9x16.toOutputAspectRatio(),
                        ),
                    )
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    CameraResult.Failure(t.toCameraError(CameraError.CameraUnavailable))
                }
            }
        }

    override suspend fun capturePhoto(request: PhotoCaptureRequest): CameraResult<CapturedMedia> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                val graph = activeGraph ?: return@withContext failure(CameraError.CameraUnavailable)
                CameraCommandValidator.notRecording(graph.recordingCoordinator.recording)?.let { error ->
                    return@withContext failure(error)
                }
                CameraCommandValidator.previewing(stateMachine.state.value.status)?.let { error ->
                    return@withContext failure(error)
                }

                val device = graph.resources.cameraDevice ?: return@withContext failure(CameraError.CameraUnavailable)
                CameraCommandValidator.sessionAvailable(graph.resources.session != null)?.let { error ->
                    return@withContext failure(error)
                }

                graph.photoCapture.capture(
                    request = request,
                    device = device,
                )
                }
            }
        }

    override suspend fun startRecording(request: VideoRecordingRequest): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                val graph = activeGraph ?: return@withContext failure(CameraError.CameraUnavailable)
                graph.recordingCoordinator.startRecording(
                    request = request,
                    config = cameraConfig,
                )
                }
            }
        }

    override suspend fun stopRecording(): CameraResult<CapturedMedia> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                val graph = activeGraph ?: return@withContext failure(CameraError.CameraUnavailable)
                graph.recordingCoordinator.stopRecording(RecordingStopReason.UserStopped)
                }
            }
        }

    override suspend fun cancelRecording(): CameraResult<Unit> =
        operationGate.run {
            releasedFailure()?.let { return@run it }

            runAction {
                withContext(executionContext.dispatcher) {
                val graph = activeGraph ?: return@withContext failure(CameraError.CameraUnavailable)
                graph.recordingCoordinator.cancelRecording(emitEvent = true)
                }
            }
        }

    override suspend fun release(): CameraResult<Unit> =
        withContext(NonCancellable) {
            operationGate.run {
                if (released) return@run CameraResult.Success(Unit)

                released = true
                val result = try {
                    withContext(executionContext.dispatcher) {
                        val lenses = activeGraph?.lensRegistry?.availableLenses().orEmpty()
                        stopInternal(releasing = true)
                        stateMachine.idle(cameraConfig, lenses)
                        CameraResult.Success(Unit)
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    CameraResult.Failure(t.toCameraError(CameraError.CameraUnavailable))
                }

                executionContext.shutdown()
                result
            }
        }

    private fun graphFor(surface: CameraPreviewSurface): Camera2EngineGraph {
        activeGraph?.takeIf { activeSurface == surface }?.let { return it }

        activeGraph?.textureViewController?.clearListener()
        activeGraph?.resources?.closeAll()

        lateinit var graph: Camera2EngineGraph
        graph = Camera2EngineGraph(
            context = context,
            outputStore = outputStore,
            previewSurface = surface,
            deviceDegreesProvider = { deviceOrientation.degrees },
            executionContext = executionContext,
            stateStore = stateMachine,
            cameraConfigProvider = { cameraConfig },
            onTextureDestroyed = {
                executionContext.scope.launch { stopPreview() }
            },
            onAnalysisFrame = { frame -> analysisFrameFlow.tryEmit(frame) },
            onRecordingLimitReached = { reason -> handleRecordingLimit(graph, reason) },
            onDeviceLost = { handleDeviceLost(graph) },
        )
        activeGraph = graph
        activeSurface = surface
        return graph
    }

    private fun handleRecordingLimit(graph: Camera2EngineGraph, reason: RecordingStopReason) {
        executionContext.scope.launch {
            operationGate.run {
                if (released || activeGraph !== graph || !graph.recordingCoordinator.recording) return@run
                runAction {
                    withContext(executionContext.dispatcher) {
                        graph.recordingCoordinator.stopRecording(reason)
                    }
                }
            }
        }
    }

    private fun handleDeviceLost(graph: Camera2EngineGraph) {
        executionContext.scope.launch {
            operationGate.run {
                val status = stateMachine.state.value.status
                if (released || activeGraph !== graph) return@run
                if (status == CameraEngineStatus.Idle || status is CameraEngineStatus.Failed) return@run
                withContext(executionContext.dispatcher) {
                    interruptRecording(graph, releasing = false)
                    if (graph.recordingCoordinator.paused) {
                        graph.resources.closeCamera()
                    } else {
                        graph.resources.closeAll()
                    }
                    failure(CameraError.CameraUnavailable, terminal = true)
                    showPausedRecording()
                }
            }
        }
    }

    private suspend fun prepareInterruptedRecording(
        config: CameraConfig,
        previewSurface: CameraPreviewSurface,
    ): Boolean {
        val coordinator = activeGraph?.recordingCoordinator?.takeIf { it.recording } ?: return false
        val resume = coordinator.paused && activeSurface == previewSurface && requestedConfig == config
        if (!resume) coordinator.stopRecording(RecordingStopReason.SystemStopped, restorePreview = false)
        return resume
    }

    private suspend fun interruptRecording(graph: Camera2EngineGraph, releasing: Boolean) {
        val coordinator = graph.recordingCoordinator
        if (!coordinator.recording) return
        val save = when (cameraConfig.backgroundRecording) {
            BackgroundRecordingMode.Discard -> {
                coordinator.cancelRecording(emitEvent = true, restorePreview = false)
                false
            }

            BackgroundRecordingMode.Save -> true
            BackgroundRecordingMode.Pause -> releasing || !coordinator.pauseRecording()
        }
        if (save) coordinator.stopRecording(RecordingStopReason.SystemStopped, restorePreview = false)
    }

    private fun showPausedRecording() {
        activeGraph?.recordingCoordinator?.takeIf { it.paused }?.progress()?.let(stateMachine::recordingPaused)
    }

    private suspend fun stopInternal(releasing: Boolean) {
        val graph = activeGraph ?: return

        stateMachine.stopping()
        graph.textureViewController.clearListener()
        deviceOrientation.disable()

        interruptRecording(graph, releasing)
        if (graph.recordingCoordinator.paused) {
            graph.resources.closeCamera()
            return
        }

        graph.resources.closeAll()
        graph.recordingCoordinator.resetRecording()
        activeGraph = null
        activeSurface = null
    }

    private fun releasedFailure(): CameraResult.Failure? =
        CameraCommandValidator.available(released)?.let { error ->
            CameraResult.Failure(error)
        }

    private suspend fun <T> runAction(
        block: suspend () -> CameraResult<T>,
    ): CameraResult<T> {
        stateMachine.actionStarted()
        return try {
            block()
        } finally {
            stateMachine.actionFinished()
        }
    }

    private suspend fun failure(
        error: CameraError,
        terminal: Boolean = false,
    ): CameraResult.Failure {
        stateMachine.failure(error, terminal)
        return CameraResult.Failure(error)
    }
}

