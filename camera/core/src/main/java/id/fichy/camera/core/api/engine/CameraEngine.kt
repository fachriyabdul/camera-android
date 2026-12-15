package id.fichy.camera.core.api.engine

import android.view.TextureView
import android.view.View
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.CameraResolutionCapabilities
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.overlay.CameraOverlayFrameProvider
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEvent
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.api.state.CameraEngineState

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

data class CameraPreviewSurface(
    val textureView: TextureView,
    val overlayFrame: View? = null,
    val overlayFrameProvider: CameraOverlayFrameProvider? = null,
)

interface CameraEngine {

    val state: StateFlow<CameraEngineState>

    val events: SharedFlow<CameraEvent>

    val analysisFrames: Flow<LumaFrame>

    suspend fun startPreview(
        config: CameraConfig = CameraConfig(),
        previewSurface: CameraPreviewSurface,
    ): CameraResult<Unit>

    suspend fun stopPreview(): CameraResult<Unit>

    suspend fun pausePreview(): CameraResult<Unit>

    suspend fun resumePreview(): CameraResult<Unit>

    suspend fun switchLens(): CameraResult<CameraLens>

    suspend fun setLens(
        lens: CameraLens,
    ): CameraResult<Unit>

    suspend fun updateStreamConfig(
        config: CameraStreamConfig,
    ): CameraResult<Unit>

    suspend fun setZoom(
        ratio: Float,
    ): CameraResult<Unit>

    suspend fun focusAt(
        x: Float,
        y: Float,
    ): CameraResult<Unit>

    suspend fun lockFocus(): CameraResult<Unit>

    suspend fun unlockFocus(): CameraResult<Unit>

    suspend fun getResolutionCapabilities(
        lens: CameraLens,
        streamConfig: CameraStreamConfig = CameraStreamConfig(),
    ): CameraResult<CameraResolutionCapabilities>

    suspend fun capturePhoto(
        request: PhotoCaptureRequest,
    ): CameraResult<CapturedMedia>

    suspend fun startRecording(
        request: VideoRecordingRequest,
    ): CameraResult<Unit>

    suspend fun stopRecording(): CameraResult<CapturedMedia>

    suspend fun cancelRecording(): CameraResult<Unit>

    suspend fun release(): CameraResult<Unit>
}

