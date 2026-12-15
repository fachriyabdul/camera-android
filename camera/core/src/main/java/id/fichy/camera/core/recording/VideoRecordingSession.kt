package id.fichy.camera.core.recording

import android.Manifest
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.SystemClock
import android.util.Size
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.RecordingAudioMode
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.NormalizedRect
import id.fichy.camera.core.api.media.RecordingBitrate
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.RecordingProgress
import id.fichy.camera.core.api.state.RecordingStopReason
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.api.storage.PendingCameraOutput
import id.fichy.camera.core.camera2.device.CameraPermissionChecker
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.PreviewSessionController
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.state.CameraStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

internal class VideoRecordingSession(
    private val context: Context,
    private val outputStore: CameraOutputStore,
    private val textureViewController: TexturePreviewRenderer,
    private val resources: Camera2SessionResources,
    sessionFactory: Camera2SessionFactory,
    backgroundHandler: Handler,
    scope: CoroutineScope,
    private val permissionChecker: CameraPermissionChecker,
    private val videoPipeline: MediaRecorderController,
    private val stateMachine: CameraStateStore,
    private val previewSession: PreviewSessionController,
    characteristicsProvider: () -> CameraCharacteristics?,
    private val onLimitReached: (RecordingStopReason) -> Unit,
    private val isTurnedFromPreview: () -> Boolean = { false },
) {
    var recording: Boolean = false
        private set

    var paused: Boolean = false
        private set

    private val clock = RecordingClock()
    private val ticker = RecordingTicker(scope)
    private val sessionOpener = RecordingSessionOpener(
        resources = resources,
        textureViewController = textureViewController,
        sessionFactory = sessionFactory,
        backgroundHandler = backgroundHandler,
        characteristicsProvider = characteristicsProvider,
    )
    private var activeRequest: VideoRecordingRequest? = null
    private var activeReservation: PendingCameraOutput? = null
    private var activeVisibleRegion: NormalizedRect? = null

    suspend fun startRecording(
        request: VideoRecordingRequest,
        config: CameraConfig,
    ): CameraResult<Unit> {
        startPreconditionError(config)?.let { return failure(it) }

        val audioEnabled = config.audioMode == RecordingAudioMode.Enabled
        val size = resources.videoSize ?: resources.previewSize
        if (size.width <= 0 || size.height <= 0) {
            return failure(CameraError.PreviewUnavailable)
        }

        val reservation = runCatching { outputStore.create(request.displayName, "video/mp4") }
            .getOrNull() ?: return failure(CameraError.StorageUnavailable)

        return try {
            activeReservation = reservation
            val mediaRecorder = videoPipeline.prepareRecorder(
                outputUri = reservation.uri,
                size = size,
                frameRate = request.frameRate,
                bitRate = bitRateFor(request, size),
                maxDurationMs = request.maxDurationMs,
                maxFileSizeKb = request.maxFileSizeKb,
                audioEnabled = audioEnabled,
                onLimitReached = onLimitReached,
            )

            activeVisibleRegion = recordingVisibleRegion(
                stream = config.streamConfig,
                videoWidth = size.width,
                videoHeight = size.height,
                rotationDegrees = videoPipeline.orientationHint,
                viewAspect = textureViewController.viewAspect(),
                turned = isTurnedFromPreview(),
            )

            sessionOpener.open(mediaRecorder.surface)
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

    fun pauseRecording(): Boolean {
        if (!recording) return false
        if (paused) return true
        if (!videoPipeline.pauseRecording()) return false
        paused = true
        clock.pause(SystemClock.elapsedRealtime())
        ticker.stop()
        return true
    }

    suspend fun resumeRecording() {
        try {
            sessionOpener.open(requireNotNull(videoPipeline.surface))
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
        ticker.stop()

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
                discardOutput(reservation, restorePreview)
                return stopFailed(CameraError.RecordingStopFailed)
            }

            val file = runCatching { reservation.commit() }.getOrNull() ?: run {
                discardOutput(reservation, restorePreview)
                return stopFailed(CameraError.RecordingStopFailed)
            }
            val output = file.copy(durationMs = durationMs, visibleRegion = visibleRegion)

            if (restorePreview) previewSession.createPreview()
            stateMachine.recordingSaved(output, reason)
            return CameraResult.Success(output)
        } catch (t: Throwable) {
            discardOutput(reservation, restorePreview)
            if (t is CancellationException) throw t
            return stopFailed(t.toCameraError(CameraError.RecordingStopFailed))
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
        ticker.stop()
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
        ticker.stop()
    }

    private fun startPreconditionError(config: CameraConfig): CameraError? = when {
        recording -> CameraError.AlreadyRecording
        stateMachine.state.value.status !is CameraEngineStatus.Previewing -> CameraError.PreviewUnavailable
        config.audioMode == RecordingAudioMode.Enabled &&
            !permissionChecker.has(Manifest.permission.RECORD_AUDIO) -> CameraError.MicrophoneUnavailable
        else -> null
    }

    private fun bitRateFor(request: VideoRecordingRequest, size: Size): Int =
        when (val bitrate = request.bitrate) {
            RecordingBitrate.Auto -> RecordingBitratePolicy.calculateRecommendedBitrate(size, request.frameRate)
            is RecordingBitrate.Fixed -> bitrate.bitsPerSecond
        }

    private suspend fun discardOutput(reservation: PendingCameraOutput?, restorePreview: Boolean) {
        reservation?.abort()
        if (restorePreview) previewSession.createPreview()
    }

    private suspend fun stopFailed(error: CameraError): CameraResult.Failure {
        stateMachine.recordingFailed(error)
        return CameraResult.Failure(error)
    }

    private fun startTicker() {
        ticker.start(shouldTick = { recording }) {
            stateMachine.recordingElapsed(elapsedDurationMs())
        }
    }

    private fun elapsedDurationMs(): Long = clock.elapsed(SystemClock.elapsedRealtime())

    private suspend fun failure(error: CameraError): CameraResult.Failure {
        stateMachine.failure(error)
        return CameraResult.Failure(error)
    }
}
