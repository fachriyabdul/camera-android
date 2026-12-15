package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Handler
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.focus.FocusRegion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal class AutofocusRunner(
    private val resources: Camera2SessionResources,
    private val backgroundHandler: Handler,
    private val requests: PreviewRequestBuilder,
) {
    suspend fun run(region: FocusRegion): CameraResult<FocusOutcome> {
        val session = resources.session
        if (session == null || resources.cameraDevice == null) {
            return CameraResult.Failure(CameraError.PreviewUnavailable)
        }
        val watcher = AutofocusWatcher()
        val outcome = CompletableDeferred<FocusOutcome>()
        val resultListener = object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureCompleted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                result: TotalCaptureResult,
            ) {
                watcher.onResult(result.frameNumber, result.get(CaptureResult.CONTROL_AF_STATE))
                    ?.let(outcome::complete)
            }
        }
        val triggerListener = object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureStarted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                timestamp: Long,
                frameNumber: Long,
            ) {
                watcher.onTriggerStarted(frameNumber)
            }
        }
        val previous = resources.focus
        return try {
            resources.focus = FocusSetting(region = region, locked = true)
            val builder = requests.repeating() ?: run {
                resources.focus = previous
                return CameraResult.Failure(CameraError.PreviewUnavailable)
            }
            session.setRepeatingRequest(builder.build(), resultListener, backgroundHandler)
            session.capture(
                Camera2CaptureRequestFactory.withAfTrigger(builder).build(),
                triggerListener,
                backgroundHandler,
            )
            CameraResult.Success(withTimeoutOrNull(TIMEOUT_MS) { outcome.await() } ?: FocusOutcome.NotFocused)
        } catch (t: Throwable) {
            resources.focus = previous
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    private companion object {
        const val TIMEOUT_MS = 3_000L
    }
}
