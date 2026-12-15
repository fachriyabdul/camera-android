package id.fichy.camera.core.recording

import android.Manifest
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.SystemClock
import android.view.Surface
import id.fichy.camera.core.api.state.RecordingProgress
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.api.config.PreviewScaleMode
import id.fichy.camera.core.sizing.toPreviewDisplayRatio
import id.fichy.camera.core.api.media.NormalizedRect
import id.fichy.camera.core.api.config.RecordingAudioMode
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.RecordingBitrate
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.RecordingStopReason
import id.fichy.camera.core.camera2.device.CameraPermissionChecker
import id.fichy.camera.core.camera2.session.Camera2CaptureRequestFactory
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.Camera2SurfaceTargets
import id.fichy.camera.core.camera2.session.PreviewSessionController
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.state.CameraStateStore
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.api.storage.PendingCameraOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class VideoRecordingSession(
    private val context: Context,
    private val outputStore: CameraOutputStore,
    private val textureViewController: TexturePreviewRenderer,
    private val resources: Camera2SessionResources,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val scope: CoroutineScope,
    private val permissionChecker: CameraPermissionChecker,
    private val videoPipeline: MediaRecorderController,
    private val stateMachine: CameraStateStore,
    private val previewSession: PreviewSessionController,
    private val characteristicsProvider: () -> CameraCharacteristics?,
    private val onLimitReached: (RecordingStopReason) -> Unit,
    private val isTurnedFromPreview: () -> Boolean = { false },
) {
    var recording: Boolean = false
        private set

    var paused: Boolean = false
        private set

    private val clock = RecordingClock()
    private var activeRequest: VideoRecordingRequest? = null
    private var activeReservation: PendingCameraOutput? = null
    private var activeVisibleRegion: NormalizedRect? = null
    private var ticker: Job? = null

    suspend fun startRecording(
        request: VideoRecordingRequest,
        config: CameraConfig,
    ): CameraResult<Unit> {
        if (recording) return failure(CameraError.AlreadyRecording)
        if (stateMachine.state.value.status !is CameraEngineStatus.Previewing) {
            return failure(CameraError.PreviewUnavailable)
        }
        val audioEnabled = config.audioMode == RecordingAudioMode.Enabled
        if (audioEnabled && !permissionChecker.has(Manifest.permission.RECORD_AUDIO)) {
            return failure(CameraError.MicrophoneUnavailable)
        }

        val size = resources.videoSize ?: resources.previewSize
        if (size.width <= 0 || size.height <= 0) {
            return failure(CameraError.PreviewUnavailable)
        }

        val reservation = runCatching { outputStore.create(request.displayName, "video/mp4") }
            .getOrNull() ?: return failure(CameraError.StorageUnavailable)

        return try {
            activeReservation = reservation
            val bitRate = when (val bitrate = request.bitrate) {
                RecordingBitrate.Auto -> RecordingBitratePolicy.calculateRecommendedBitrate(size, request.frameRate)
                is RecordingBitrate.Fixed -> bitrate.bitsPerSecond
            }
            val mediaRecorder = videoPipeline.prepareRecorder(
                outputUri = reservation.uri,
                size = size,
                frameRate = request.frameRate,
                bitRate = bitRate,
                maxDurationMs = request.maxDurationMs,
                maxFileSizeKb = request.maxFileSizeKb,
                audioEnabled = audioEnabled,
                onLimitReached = onLimitReached,
            )

            val stream = config.streamConfig
            activeVisibleRegion = if (stream.videoAspectRatio == null || stream.cropMode == CropMode.ToPreview) {
                VideoVisibleRegion.compute(
                    videoWidth = size.width,
                    videoHeight = size.height,
                    rotationDegrees = videoPipeline.orientationHint,
                    viewAspect = textureViewController.viewAspect()
                        .takeIf { stream.previewScaleMode == PreviewScaleMode.Cover },
                    targetAspect = stream.videoAspectRatio?.toPreviewDisplayRatio(),
                    turned = isTurnedFromPreview(),
                )
            } else {
                null
            }

            openRecordingSession(mediaRecorder.surface)
            videoPipeline.startRecording()

            recording = true
            activeRequest = request
            clock.start(SystemClock.elapsedRealtime())
            stateMachine.recordingStarted(request)
            startTicker()
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            activeReservation?.abort()
            activeReservation = null
            if (t is CancellationException) throw t
            resetRecording()
            videoPipeline.release()
            previewSession.createPreview()
            failure(t.toCameraError(CameraError.RecordingStartFailed))
        }
    }

    private suspend fun openRecordingSession(recorderSurface: Surface) {
        val device = resources.cameraDevice ?: error("No camera")
        val previewSurface = textureViewController.surface(resources.previewSize) ?: error("No SurfaceTexture")

        resources.closeSession()
        val captureRequest = Camera2CaptureRequestFactory.recording(
            device = device,
            previewSurface = previewSurface,
            recorderSurface = recorderSurface,
            characteristics = characteristicsProvider(),
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
        )
        resources.session = sessionFactory.createSession(
            device = device,
            targets = Camera2SurfaceTargets.recordingSessionOutputs(
                preview = previewSurface,
                recorder = recorderSurface,
            ),
        )
        resources.recorderSurface = recorderSurface
        resources.session?.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
    }

    fun pauseRecording(): Boolean {
        if (!recording) return false
        if (paused) return true
        if (!videoPipeline.pauseRecording()) return false
        paused = true
        clock.pause(SystemClock.elapsedRealtime())
        ticker?.cancel()
        ticker = null
        return true
    }

    suspend fun resumeRecording() {
        try {
            openRecordingSession(requireNotNull(videoPipeline.surface))
            videoPipeline.resumeRecording()
            paused = false
            clock.resume(SystemClock.elapsedRealtime())
            progress()?.let(stateMachine::recordingResumed)
            startTicker()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            stopRecording(RecordingStopReason.SystemStopped)
        }
    }

    fun progress(): RecordingProgress? = activeRequest?.let { request ->
        RecordingProgress(
            displayName = request.displayName,
            elapsedDurationMs = elapsedDurationMs(),
            maxDurationMs = request.maxDurationMs,
            maxFileSizeKb = request.maxFileSizeKb,
            isPaused = paused,
        )
    }

    suspend fun stopRecording(
        reason: RecordingStopReason,
        restorePreview: Boolean = true,
    ): CameraResult<CapturedMedia> {
        if (!recording) {
            return failure(CameraError.NotRecording)
        }

        recording = false
        paused = false
        ticker?.cancel()
        ticker = null

        val request = activeRequest
        val reservation = activeReservation
        val visibleRegion = activeVisibleRegion
        val durationMs = elapsedDurationMs()
        activeRequest = null
        activeReservation = null
        activeVisibleRegion = null

        try {
            val uri = videoPipeline.stopRecordingAndGetUri()
            if (uri == null || request == null || reservation == null) {
                reservation?.abort()
                if (restorePreview) previewSession.createPreview()
                stateMachine.recordingFailed(CameraError.RecordingStopFailed)
                return CameraResult.Failure(CameraError.RecordingStopFailed)
            }

            val file = runCatching { reservation.commit() }.getOrNull() ?: run {
                reservation.abort()
                if (restorePreview) previewSession.createPreview()
                stateMachine.recordingFailed(CameraError.RecordingStopFailed)
                return CameraResult.Failure(CameraError.RecordingStopFailed)
            }
            val output = file.copy(durationMs = durationMs, visibleRegion = visibleRegion)

            if (restorePreview) previewSession.createPreview()
            stateMachine.recordingSaved(output, reason)
            return CameraResult.Success(output)
        } catch (t: Throwable) {
            reservation?.abort()
            if (restorePreview) previewSession.createPreview()
            if (t is CancellationException) throw t
            val error = t.toCameraError(CameraError.RecordingStopFailed)
            stateMachine.recordingFailed(error)
            return CameraResult.Failure(error)
        }
    }

    suspend fun cancelRecording(
        emitEvent: Boolean,
        restorePreview: Boolean = true,
    ): CameraResult<Unit> {
        if (!recording) {
            return failure(CameraError.NotRecording)
        }

        recording = false
        paused = false
        ticker?.cancel()
        ticker = null
        activeRequest = null

        try {
            videoPipeline.cancelRecordingAndGetUri()
        } finally {
            activeReservation?.abort()
            activeReservation = null
        }

        if (restorePreview) previewSession.createPreview()
        stateMachine.recordingCanceled(emitEvent)
        return CameraResult.Success(Unit)
    }

    fun resetRecording() {
        recording = false
        paused = false
        activeRequest = null
        activeReservation = null
        ticker?.cancel()
        ticker = null
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive && recording) {
                stateMachine.recordingElapsed(elapsedDurationMs())
                delay(RECORDING_TICK_MS)
            }
        }
    }

    private fun elapsedDurationMs(): Long = clock.elapsed(SystemClock.elapsedRealtime())

    private suspend fun failure(error: CameraError): CameraResult.Failure {
        stateMachine.failure(error)
        return CameraResult.Failure(error)
    }

    private companion object {
        const val RECORDING_TICK_MS = 250L
    }
}

