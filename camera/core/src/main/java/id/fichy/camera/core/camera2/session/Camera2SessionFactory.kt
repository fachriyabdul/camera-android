package id.fichy.camera.core.camera2.session

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.os.Build
import android.os.Handler
import android.view.Surface
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

internal class Camera2SessionFactory(
    private val cameraManager: CameraManager,
    private val backgroundHandler: Handler,
    private val mainExecutor: Executor,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    @SuppressLint("MissingPermission")
    suspend fun openDevice(
        id: String,
        onLost: () -> Unit = {},
    ): CameraDevice = withTimeoutOrNull(TIMEOUT_MS) { suspendCancellableCoroutine<CameraDevice> { cont ->
        val opened = AtomicBoolean(false)
        cameraManager.openCamera(
            id,
            object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    if (cont.isActive) {
                        opened.set(true)
                        cont.resume(device) { _, _, _ -> this.runCatching { device.close() } }
                    } else {
                        runCatching { device.close() }
                    }
                }

                override fun onDisconnected(device: CameraDevice) {
                    runCatching { device.close() }
                    if (opened.get()) {
                        onLost()
                    } else if (cont.isActive) {
                        cont.resumeWith(Result.failure(IllegalStateException("Camera disconnected")))
                    }
                }

                override fun onError(
                    device: CameraDevice,
                    error: Int,
                ) {
                    runCatching { device.close() }
                    if (opened.get()) {
                        onLost()
                    } else if (cont.isActive) {
                        cont.resumeWith(Result.failure(IllegalStateException("Camera error $error")))
                    }
                }
            },
            backgroundHandler,
        )
    } } ?: throw IllegalStateException("Camera open timed out")

    @OptIn(ExperimentalCoroutinesApi::class)
    @Suppress("DEPRECATION")
    suspend fun createSession(
        device: CameraDevice,
        targets: List<Surface>,
    ): CameraCaptureSession = withTimeoutOrNull(TIMEOUT_MS) { suspendCancellableCoroutine<CameraCaptureSession> { cont ->
        val callback = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
                if (cont.isActive) {
                    cont.resume(session) {
                        runCatching { session.close() }
                    }
                } else {
                    runCatching { session.close() }
                }
            }

            override fun onConfigureFailed(session: CameraCaptureSession) {
                runCatching { session.close() }
                if (cont.isActive) {
                    cont.resumeWith(Result.failure(IllegalStateException("Session failed")))
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val config = SessionConfiguration(
                SessionConfiguration.SESSION_REGULAR,
                targets.map { OutputConfiguration(it) },
                mainExecutor,
                callback,
            )
            device.createCaptureSession(config)
        } else {
            device.createCaptureSession(targets, callback, backgroundHandler)
        }
    } } ?: throw IllegalStateException("Session configuration timed out")

    private companion object {
        // A callback that never fires would otherwise hold the engine mutex forever.
        const val TIMEOUT_MS = 10_000L
    }
}
