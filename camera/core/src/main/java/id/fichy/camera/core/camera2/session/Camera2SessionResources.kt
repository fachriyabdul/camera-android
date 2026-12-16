package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.media.ImageReader
import android.util.Size
import android.view.Surface
import id.fichy.camera.core.api.config.CameraResolutionSize
import id.fichy.camera.core.api.config.CameraResolvedStreamSizes
import id.fichy.camera.core.recording.MediaRecorderController
import id.fichy.camera.core.zoom.CameraZoomCalculator

internal class Camera2SessionResources(
    private val videoPipeline: MediaRecorderController,
) {
    var cameraDevice: CameraDevice? = null
    var session: CameraCaptureSession? = null
    var imageReader: ImageReader? = null
    var stillInSession: Boolean = false
    var limitShutter: Boolean = false
    var keepShutterLimited: Boolean = false
    var inSessionStillDisabled: Boolean = false
    var previewSize: Size = Size(0, 0)
    var photoSize: Size = Size(0, 0)
    var videoSize: Size? = null
    var analysisSize: Size? = null
    var analysisSource: AnalysisFrameSource? = null

    var recorderSurface: Surface? = null
    var zoomRatio: Float = CameraZoomCalculator.MIN_RATIO
    var maxZoomRatio: Float = CameraZoomCalculator.MIN_RATIO
    var focus: FocusSetting = FocusSetting()

    fun closeAnalysis() {
        runCatching { analysisSource?.close() }
        analysisSource = null
    }

    fun closeSession() {
        runCatching { session?.close() }
        session = null
        recorderSurface = null
        stillInSession = false
        limitShutter = false
    }

    fun closeAll() {
        closeCamera()
        videoPipeline.release()
    }

    fun closeCamera() {
        closeSession()
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        closeAnalysis()
        keepShutterLimited = false
        inSessionStillDisabled = false
        previewSize = Size(0, 0)
        photoSize = Size(0, 0)
        videoSize = null
        analysisSize = null
        zoomRatio = CameraZoomCalculator.MIN_RATIO
        maxZoomRatio = CameraZoomCalculator.MIN_RATIO
        focus = FocusSetting()
    }

    fun resolvedStreamSizes(): CameraResolvedStreamSizes =
        CameraResolvedStreamSizes(
            preview = previewSize.toResolutionSizeOrNull(),
            photo = photoSize.toResolutionSizeOrNull(),
            video = videoSize?.toResolutionSizeOrNull(),
        )

    private fun Size.toResolutionSizeOrNull(): CameraResolutionSize? =
        if (width > 0 && height > 0) {
            CameraResolutionSize(width = width, height = height)
        } else {
            null
        }
}

