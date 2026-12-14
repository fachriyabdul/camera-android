package id.fichy.core.camera.recording

import android.Manifest
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.SystemClock
import id.fichy.core.camera.api.config.CameraConfig
import id.fichy.core.camera.api.config.RecordingAudioMode
import id.fichy.core.camera.api.media.CapturedMedia
import id.fichy.core.camera.api.media.RecordingBitrate
import id.fichy.core.camera.api.media.VideoRecordingRequest
import id.fichy.core.camera.api.result.CameraError
import id.fichy.core.camera.api.result.CameraResult
import id.fichy.core.camera.api.state.CameraEngineStatus
import id.fichy.core.camera.api.state.RecordingStopReason
import id.fichy.core.camera.camera2.device.CameraPermissionChecker
import id.fichy.core.camera.camera2.session.Camera2CaptureRequestFactory
import id.fichy.core.camera.camera2.session.Camera2SessionFactory
import id.fichy.core.camera.camera2.session.Camera2SessionResources
import id.fichy.core.camera.camera2.session.Camera2SurfaceTargets
import id.fichy.core.camera.camera2.session.PreviewSessionController
import id.fichy.core.camera.capture.mediaStoragePath
import id.fichy.core.camera.error.toCameraError
import id.fichy.core.camera.preview.TexturePreviewRenderer
import id.fichy.core.camera.state.CameraStateStore
import id.fichy.core.storage.file.FileStorage
import id.fichy.core.storage.file.model.FileTarget
import id.fichy.core.storage.file.PendingFile
import id.fichy.core.storage.file.result.getOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class VideoRecordingSession(
    private val context: Context,
    private val fileStorage: FileStorage,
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
) {
    var recording: Boolean = false
        private set

    private var finishingRecording = false
    private var activeRequest: VideoRecordingRequest? = null
    private var activeReservation: PendingFile? = null
    private var activeStartedAtMs = 0L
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

        val mime = "video/mp4"
        val reservation = fileStorage.createPending(
            FileTarget(
                location = request.location,
                path = mediaStoragePath(request.location, request.directory, request.displayName),
                mimeType = mime,
            ),
        ).getOrNull() ?: return failure(CameraError.StorageUnavailable)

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
                onLimitReached = { reason ->
                    scope.launch { stopRecording(reason) }
                },
            )

            val device = resources.cameraDevice ?: error("No camera")
            val previewSurface = textureViewController.surface(resources.previewSize) ?: error("No SurfaceTexture")
            val recorderSurface = mediaRecorder.surface

            resources.closeSession()
            val captureRequest = Camera2CaptureRequestFactory.recording(
                device = device,
                previewSurface = previewSurface,
                recorderSurface = recorderSurface,
                characteristics = characteristicsProvider(),
            )
            resources.session = sessionFactory.createSession(
                device = device,
                targets = Camera2SurfaceTargets.recordingSessionOutputs(
                    preview = previewSurface,
                    recorder = recorderSurface,
                ),
            )
            resources.session?.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
            videoPipeline.startRecording()

            recording = true
            finishingRecording = false
            activeRequest = request
            activeStartedAtMs = SystemClock.elapsedRealtime()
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

    suspend fun stopRecording(reason: RecordingStopReason): CameraResult<CapturedMedia> {
        if (!recording || finishingRecording) {
            return failure(CameraError.NotRecording)
        }

        finishingRecording = true
        recording = false
        ticker?.cancel()
        ticker = null

        val request = activeRequest
        val reservation = activeReservation
        val durationMs = elapsedDurationMs()
        activeRequest = null
        activeReservation = null
        activeStartedAtMs = 0L
        finishingRecording = false

        try {
            val uri = videoPipeline.stopRecordingAndGetUri()
            if (uri == null || request == null || reservation == null) {
                reservation?.abort()
                previewSession.createPreview()
                stateMachine.recordingFailed(CameraError.RecordingStopFailed)
                return CameraResult.Failure(CameraError.RecordingStopFailed)
            }

            val file = reservation.commit().getOrNull() ?: run {
                reservation.abort()
                previewSession.createPreview()
                stateMachine.recordingFailed(CameraError.RecordingStopFailed)
                return CameraResult.Failure(CameraError.RecordingStopFailed)
            }
            val output = CapturedMedia(
                uri = file.uri,
                displayName = file.path.fileName,
                mimeType = request.metadata.mimeType ?: "video/mp4",
                sizeBytes = file.sizeBytes,
                durationMs = durationMs,
            )

            previewSession.createPreview()
            stateMachine.recordingSaved(output, reason)
            return CameraResult.Success(output)
        } catch (t: Throwable) {
            reservation?.abort()
            previewSession.createPreview()
            if (t is CancellationException) throw t
            val error = t.toCameraError(CameraError.RecordingStopFailed)
            stateMachine.recordingFailed(error)
            return CameraResult.Failure(error)
        }
    }

    suspend fun cancelRecording(emitEvent: Boolean): CameraResult<Unit> {
        if (!recording && !finishingRecording) {
            return failure(CameraError.NotRecording)
        }

        recording = false
        finishingRecording = false
        ticker?.cancel()
        ticker = null
        activeRequest = null
        activeStartedAtMs = 0L

        try {
            videoPipeline.cancelRecordingAndGetUri()
        } finally {
            activeReservation?.abort()
            activeReservation = null
        }

        previewSession.createPreview()
        stateMachine.recordingCanceled(emitEvent)
        return CameraResult.Success(Unit)
    }

    fun resetRecording() {
        recording = false
        finishingRecording = false
        activeRequest = null
        activeReservation = null
        activeStartedAtMs = 0L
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

    private fun elapsedDurationMs(): Long =
        if (activeStartedAtMs == 0L) {
            0L
        } else {
            SystemClock.elapsedRealtime() - activeStartedAtMs
        }

    private suspend fun failure(error: CameraError): CameraResult.Failure {
        stateMachine.failure(error)
        return CameraResult.Failure(error)
    }

    private companion object {
        const val RECORDING_TICK_MS = 250L
    }
}

