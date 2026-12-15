package id.fichy.camera.core.sizing

import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.params.StreamConfigurationMap
import android.util.Size
import android.view.Surface
import id.fichy.camera.core.camera2.device.hardwareLevel
import id.fichy.camera.core.camera2.device.isFrontFacing
import id.fichy.camera.core.preview.TexturePreviewLayoutCalculator
import kotlin.math.abs

internal object PreviewSizeSelector {
    fun select(
        map: StreamConfigurationMap,
        chars: CameraCharacteristics,
        targetAspect: Float,
        displayRotation: Int = Surface.ROTATION_0,
    ): Size {
        val choices = map.getOutputSizes(SurfaceTexture::class.java) ?: return Size(1280, 720)
        val selected = select(
            choices = choices.map { it.toCandidate() },
            hardwareLevel = chars.hardwareLevel(),
            isFront = chars.isFrontFacing(),
            sensorOrientationDegrees = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
            targetAspect = targetAspect,
            displayRotation = displayRotation,
        )
        return choices.firstOrNull { it.width == selected.width && it.height == selected.height }
            ?: Size(selected.width, selected.height)
    }

    fun select(
        choices: List<CameraSizeCandidate>,
        hardwareLevel: Int,
        isFront: Boolean,
        sensorOrientationDegrees: Int,
        targetAspect: Float,
        displayRotation: Int = Surface.ROTATION_0,
    ): CameraSizeCandidate {
        val maxArea = when {
            hardwareLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> 1920 * 1080
            isFront -> 1280 * 720
            else -> 1920 * 1080
        }
        fun aspectDelta(size: CameraSizeCandidate): Float =
            abs(displayAspectRatio(size, sensorOrientationDegrees, displayRotation) - targetAspect)

        val byAspectThenArea = compareBy<CameraSizeCandidate>({ aspectDelta(it) }).thenByDescending { it.area }
        return choices.filter { it.area <= maxArea }.sortedWith(byAspectThenArea).firstOrNull()
            ?: choices.minWith(byAspectThenArea)
    }

    fun displayAspectRatio(
        size: Size,
        sensorOrientationDegrees: Int,
        displayRotation: Int = Surface.ROTATION_0,
    ): Float = displayAspectRatio(size.toCandidate(), sensorOrientationDegrees, displayRotation)

    fun displayAspectRatio(
        size: CameraSizeCandidate,
        sensorOrientationDegrees: Int,
        displayRotation: Int = Surface.ROTATION_0,
    ): Float {
        val bufferDimensions = TexturePreviewLayoutCalculator.bufferDimensions(
            previewWidth = size.width,
            previewHeight = size.height,
            displayRotation = displayRotation,
            sensorOrientationDegrees = sensorOrientationDegrees,
        )
        return bufferDimensions.width.toFloat() / bufferDimensions.height.toFloat()
    }
}
