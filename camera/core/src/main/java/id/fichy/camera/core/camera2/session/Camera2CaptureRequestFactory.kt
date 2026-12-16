package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraMetadata
import android.graphics.Rect
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.view.Surface
import android.hardware.camera2.params.MeteringRectangle
import id.fichy.camera.core.zoom.CameraZoomCalculator

internal object Camera2CaptureRequestFactory {

    fun still(
        device: CameraDevice,
        imageSurface: Surface,
        characteristics: CameraCharacteristics? = null,
        zoomRatio: Float = CameraZoomCalculator.MIN_RATIO,
        focus: FocusSetting = FocusSetting(),
        limitMotionBlur: Boolean = false,
    ): CaptureRequest.Builder =
        device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
            Camera2SurfaceTargets.stillCaptureTargets(imageSurface).forEach(::addTarget)
            applyFocus(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE, focus)
            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
            applyZoom(characteristics, zoomRatio)
            if (limitMotionBlur) limitShutter(characteristics)
        }

    fun preview(
        device: CameraDevice,
        previewSurface: Surface,
        characteristics: CameraCharacteristics?,
        analysisSurface: Surface? = null,
        zoomRatio: Float = CameraZoomCalculator.MIN_RATIO,
        focus: FocusSetting = FocusSetting(),
    ): CaptureRequest.Builder =
        repeating(
            device = device,
            template = CameraDevice.TEMPLATE_PREVIEW,
            surfaces = Camera2SurfaceTargets.previewRepeatingTargets(previewSurface, analysisSurface),
            afMode = CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE,
            characteristics = characteristics,
            zoomRatio = zoomRatio,
            focus = focus,
        )

    fun withAfTrigger(builder: CaptureRequest.Builder): CaptureRequest.Builder =
        builder.apply {
            set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
        }

    fun recording(
        device: CameraDevice,
        previewSurface: Surface,
        recorderSurface: Surface,
        characteristics: CameraCharacteristics?,
        zoomRatio: Float = CameraZoomCalculator.MIN_RATIO,
        focus: FocusSetting = FocusSetting(),
    ): CaptureRequest.Builder =
        repeating(
            device = device,
            template = CameraDevice.TEMPLATE_RECORD,
            surfaces = Camera2SurfaceTargets.recordingSessionOutputs(
                preview = previewSurface,
                recorder = recorderSurface,
            ),
            afMode = CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO,
            characteristics = characteristics,
            zoomRatio = zoomRatio,
            focus = focus,
        )

    private fun repeating(
        device: CameraDevice,
        template: Int,
        surfaces: List<Surface>,
        afMode: Int,
        characteristics: CameraCharacteristics?,
        zoomRatio: Float = CameraZoomCalculator.MIN_RATIO,
        focus: FocusSetting = FocusSetting(),
    ): CaptureRequest.Builder =
        device.createCaptureRequest(template).apply {
            surfaces.forEach(::addTarget)
            set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
            applyFocus(afMode, focus)
            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
            set(CaptureRequest.EDGE_MODE, CameraMetadata.EDGE_MODE_FAST)
            set(CaptureRequest.NOISE_REDUCTION_MODE, CameraMetadata.NOISE_REDUCTION_MODE_FAST)
            set(
                CaptureRequest.COLOR_CORRECTION_ABERRATION_MODE,
                CameraMetadata.COLOR_CORRECTION_ABERRATION_MODE_FAST,
            )
            set(CaptureRequest.TONEMAP_MODE, CameraMetadata.TONEMAP_MODE_FAST)
            characteristics?.let {
                selectStable30FpsRange(it)?.let { range ->
                    set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, range)
                }
            }
            applyZoom(characteristics, zoomRatio)
        }

    private fun CaptureRequest.Builder.applyFocus(defaultMode: Int, focus: FocusSetting) {
        set(CaptureRequest.CONTROL_AF_MODE, focus.afMode(defaultMode))
        focus.region?.let { region ->
            set(
                CaptureRequest.CONTROL_AF_REGIONS,
                arrayOf(
                    MeteringRectangle(
                        region.left,
                        region.top,
                        region.width,
                        region.height,
                        MeteringRectangle.METERING_WEIGHT_MAX,
                    ),
                ),
            )
        }
    }

    private fun CaptureRequest.Builder.applyZoom(
        characteristics: CameraCharacteristics?,
        zoomRatio: Float,
    ) {
        if (zoomRatio <= CameraZoomCalculator.MIN_RATIO) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            set(CaptureRequest.CONTROL_ZOOM_RATIO, zoomRatio)
            return
        }
        val active = characteristics
            ?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            ?: return
        val region = CameraZoomCalculator.cropRegion(
            activeLeft = active.left,
            activeTop = active.top,
            activeWidth = active.width(),
            activeHeight = active.height(),
            ratio = zoomRatio,
        )
        set(CaptureRequest.SCALER_CROP_REGION, Rect(region.left, region.top, region.right, region.bottom))
    }
}

internal fun CaptureRequest.Builder.limitShutter(characteristics: CameraCharacteristics?) {
    val ranges = characteristics?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.toList().orEmpty()
    selectFixed30FpsRange(ranges)?.let { set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }
}
