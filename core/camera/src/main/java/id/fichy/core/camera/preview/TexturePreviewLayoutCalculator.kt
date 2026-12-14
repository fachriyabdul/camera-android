package id.fichy.core.camera.preview

import android.view.Surface
import id.fichy.core.camera.api.config.PreviewScaleMode
import kotlin.math.max
import kotlin.math.min

internal data class PreviewTransform(
    val bufferWidth: Float,
    val bufferHeight: Float,
    val scale: Float,
    val dx: Float,
    val dy: Float,
    val rotationDegrees: Float,
)

internal data class PreviewTransformSnapshot(
    val viewWidth: Int,
    val viewHeight: Int,
    val bufferWidth: Float,
    val bufferHeight: Float,
    val scale: Float,
    val dx: Float,
    val dy: Float,
    val rotationDegrees: Float,
) {
    val contentWidth: Float
        get() = bufferWidth * scale

    val contentHeight: Float
        get() = bufferHeight * scale

    val isValid: Boolean
        get() = viewWidth > 0 &&
            viewHeight > 0 &&
            bufferWidth > 0f &&
            bufferHeight > 0f &&
            scale > 0f &&
            dx.isFinite() &&
            dy.isFinite() &&
            rotationDegrees.isFinite() &&
            contentWidth.isFinite() &&
            contentHeight.isFinite()
}

internal data class PreviewBufferSize(
    val width: Int,
    val height: Int,
)

internal object TexturePreviewLayoutCalculator {
    fun calculate(
        viewWidth: Int,
        viewHeight: Int,
        previewWidth: Int,
        previewHeight: Int,
        displayRotation: Int,
        sensorOrientationDegrees: Int,
        scaleMode: PreviewScaleMode,
    ): PreviewTransform {
        val bufferDimensions = bufferDimensions(
            previewWidth = previewWidth,
            previewHeight = previewHeight,
            displayRotation = displayRotation,
            sensorOrientationDegrees = sensorOrientationDegrees,
        )
        val bufferWidth = bufferDimensions.width.toFloat()
        val bufferHeight = bufferDimensions.height.toFloat()
        val widthScale = viewWidth / bufferWidth
        val heightScale = viewHeight / bufferHeight
        val scale = when (scaleMode) {
            PreviewScaleMode.Cover -> max(widthScale, heightScale)
            PreviewScaleMode.Fit -> min(widthScale, heightScale)
        }
        val scaledWidth = bufferWidth * scale
        val scaledHeight = bufferHeight * scale

        return PreviewTransform(
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            scale = scale,
            dx = (viewWidth - scaledWidth) / 2f,
            dy = (viewHeight - scaledHeight) / 2f,
            rotationDegrees = displayRotation.toDegrees().toMatrixRotationDegrees(),
        )
    }

    fun bufferDimensions(
        previewWidth: Int,
        previewHeight: Int,
        displayRotation: Int,
        sensorOrientationDegrees: Int,
    ): PreviewBufferSize {
        val dimensionsSwapped = areDimensionsSwapped(
            displayRotationDegrees = displayRotation.toDegrees(),
            sensorOrientationDegrees = sensorOrientationDegrees.normalizeDegrees(),
        )
        return if (dimensionsSwapped) {
            PreviewBufferSize(width = previewHeight, height = previewWidth)
        } else {
            PreviewBufferSize(width = previewWidth, height = previewHeight)
        }
    }

    private fun areDimensionsSwapped(
        displayRotationDegrees: Int,
        sensorOrientationDegrees: Int,
    ): Boolean = when (displayRotationDegrees) {
        0, 180 -> sensorOrientationDegrees == 90 || sensorOrientationDegrees == 270
        90, 270 -> sensorOrientationDegrees == 0 || sensorOrientationDegrees == 180
        else -> false
    }

    private fun Int.toDegrees(): Int = when (this) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    private fun Int.normalizeDegrees(): Int =
        ((this % 360) + 360) % 360

    private fun Int.toMatrixRotationDegrees(): Float = when (this) {
        90 -> -90f
        180 -> 180f
        270 -> 90f
        else -> 0f
    }
}
