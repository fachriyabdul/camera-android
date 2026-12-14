package id.fichy.core.camera.camera2.session

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.media.ImageReader
import android.util.Size
import android.view.Surface
import id.fichy.core.camera.api.config.CameraResolutionSize
import id.fichy.core.camera.api.config.CameraResolvedStreamSizes
import id.fichy.core.camera.recording.MediaRecorderController
import id.fichy.core.camera.zoom.CameraZoomCalculator

internal class Camera2SessionResources(
    private val videoPipeline: MediaRecorderController,
) {
    var cameraDevice: CameraDevice? = null
    var session: CameraCaptureSession? = null
    var imageReader: ImageReader? = null
    var previewSize: Size = Size(0, 0)
    var photoSize: Size = Size(0, 0)
    var videoSize: Size? = null
    var analysisSize: Size? = null
    var analysisSource: AnalysisFrameSource? = null
    // Non-null only while a recording session is open; zoom must then keep feeding the recorder.
    var recorderSurface: Surface? = null
    var zoomRatio: Float = CameraZoomCalculator.MIN_RATIO
    var maxZoomRatio: Float = CameraZoomCalculator.MIN_RATIO

    fun closeAnalysis() {
        runCatching { analysisSource?.close() }
        analysisSource = null
    }

    fun closeSession() {
        runCatching { session?.close() }
        session = null
        recorderSurface = null
    }

    fun closeAll() {
        closeSession()
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        closeAnalysis()
        videoPipeline.release()
        previewSize = Size(0, 0)
        photoSize = Size(0, 0)
        videoSize = null
        analysisSize = null
        zoomRatio = CameraZoomCalculator.MIN_RATIO
        maxZoomRatio = CameraZoomCalculator.MIN_RATIO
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
