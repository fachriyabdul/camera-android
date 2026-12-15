package id.fichy.camera.core.camera2.controller

import android.content.Context
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.CameraResolutionCapabilities
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineState
import id.fichy.camera.core.api.state.CameraEvent
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.api.storage.CameraOutputStore
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal class Camera2Engine(
    context: Context,
    outputStore: CameraOutputStore,
) : CameraEngine {

    private val runtime = EngineRuntime(context, outputStore)
    private val analysisFrameFlow = MutableSharedFlow<LumaFrame>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val interruption = RecordingInterruption(runtime)
    private val graphs = EngineGraphProvider(
        runtime = runtime,
        onTextureDestroyed = { runtime.executionContext.scope.launch { lifecycle.stop() } },
        onAnalysisFrame = { frame -> analysisFrameFlow.tryEmit(frame) },
        onRecordingLimitReached = interruption::onLimitReached,
        onDeviceLost = interruption::onDeviceLost,
    )
    private val lifecycle: PreviewLifecycle = PreviewLifecycle(runtime, graphs, interruption)
    private val playback = PreviewPlayback(runtime)
    private val configCommands = EngineConfigCommands(runtime)
    private val viewfinder = ViewfinderCommands(runtime)
    private val capabilities = ResolutionCapabilitiesQuery(runtime)
    private val photo = PhotoCommands(runtime)
    private val recording = RecordingCommands(runtime)

    override val state: StateFlow<CameraEngineState> = runtime.stateStore.state
    override val events: SharedFlow<CameraEvent> = runtime.stateStore.events
    override val analysisFrames: Flow<LumaFrame> = analysisFrameFlow

    override suspend fun startPreview(
        config: CameraConfig,
        previewSurface: CameraPreviewSurface,
    ): CameraResult<Unit> = lifecycle.start(config, previewSurface)

    override suspend fun stopPreview(): CameraResult<Unit> = lifecycle.stop()

    override suspend fun release(): CameraResult<Unit> = lifecycle.release()

    override suspend fun pausePreview(): CameraResult<Unit> = playback.pause()

    override suspend fun resumePreview(): CameraResult<Unit> = playback.resume()

    override suspend fun switchLens(): CameraResult<CameraLens> = configCommands.switchLens()

    override suspend fun setLens(lens: CameraLens): CameraResult<Unit> = configCommands.setLens(lens)

    override suspend fun updateStreamConfig(config: CameraStreamConfig): CameraResult<Unit> =
        configCommands.updateStreamConfig(config)

    override suspend fun setZoom(ratio: Float): CameraResult<Unit> = viewfinder.setZoom(ratio)

    override suspend fun focusAt(x: Float, y: Float): CameraResult<Unit> = viewfinder.focusAt(x, y)

    override suspend fun lockFocus(): CameraResult<Unit> = viewfinder.lockFocus()

    override suspend fun unlockFocus(): CameraResult<Unit> = viewfinder.unlockFocus()

    override suspend fun getResolutionCapabilities(
        lens: CameraLens,
        streamConfig: CameraStreamConfig,
    ): CameraResult<CameraResolutionCapabilities> = capabilities.resolve(lens, streamConfig)

    override suspend fun capturePhoto(request: PhotoCaptureRequest): CameraResult<CapturedMedia> =
        photo.capture(request)

    override suspend fun startRecording(request: VideoRecordingRequest): CameraResult<Unit> =
        recording.start(request)

    override suspend fun stopRecording(): CameraResult<CapturedMedia> = recording.stop()

    override suspend fun cancelRecording(): CameraResult<Unit> = recording.cancel()
}
