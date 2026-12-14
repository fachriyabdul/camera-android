package id.fichy.camera.core.capture

import android.graphics.Rect
import android.view.TextureView
import android.view.View
import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.api.overlay.CameraOverlayFrameProvider
import id.fichy.camera.core.preview.PreviewTransformSnapshot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal fun interface OverlayFrameMapper {
    fun map(frame: CameraOverlayFrame): CameraOverlayFrame

    companion object {
        val Identity = OverlayFrameMapper { frame -> frame }
    }
}

internal data class ImageCropRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int
        get() = right - left

    val height: Int
        get() = bottom - top

    val isValid: Boolean
        get() = width > 0 && height > 0
}

internal fun mapOverlayFrameToImageCrop(
    overlayFrame: CameraOverlayFrame?,
    textureWidth: Int,
    textureHeight: Int,
    imageWidth: Int,
    imageHeight: Int,
    overlayFrameMapper: OverlayFrameMapper = OverlayFrameMapper.Identity,
): ImageCropRect? {
    if (
        overlayFrame == null ||
        !overlayFrame.isValid ||
        textureWidth <= 0 ||
        textureHeight <= 0 ||
        imageWidth <= 0 ||
        imageHeight <= 0
    ) {
        return null
    }

    val bufferFrame = overlayFrameMapper.map(overlayFrame)
    if (!bufferFrame.isValid) return null

    return mapOverlayFrameToImageCrop(
        overlayFrame = bufferFrame,
        previewTransform = PreviewTransformSnapshot(
            viewWidth = textureWidth,
            viewHeight = textureHeight,
            bufferWidth = textureWidth.toFloat(),
            bufferHeight = textureHeight.toFloat(),
            scale = 1f,
            dx = 0f,
            dy = 0f,
            rotationDegrees = 0f,
        ),
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )
}

internal fun mapOverlayFrameToImageCrop(
    overlayFrame: CameraOverlayFrame?,
    previewTransform: PreviewTransformSnapshot?,
    imageWidth: Int,
    imageHeight: Int,
): ImageCropRect? {
    if (
        overlayFrame == null ||
        !overlayFrame.isValid ||
        previewTransform == null ||
        !previewTransform.isValid ||
        imageWidth <= 0 ||
        imageHeight <= 0
    ) {
        return null
    }

    val overlayRect = overlayFrame.toFloatCropRect()
    val viewRect = FloatCropRect(
        left = 0f,
        top = 0f,
        right = previewTransform.viewWidth.toFloat(),
        bottom = previewTransform.viewHeight.toFloat(),
    )
    val contentRect = FloatCropRect(
        left = previewTransform.dx,
        top = previewTransform.dy,
        right = previewTransform.dx + previewTransform.contentWidth,
        bottom = previewTransform.dy + previewTransform.contentHeight,
    )
    if (!contentRect.isValid) return null

    val visibleOverlay = overlayRect
        .intersect(viewRect)
        ?.intersect(contentRect)
        ?: return null

    val leftRatio = ((visibleOverlay.left - contentRect.left) / contentRect.width).coerceIn(0f, 1f)
    val topRatio = ((visibleOverlay.top - contentRect.top) / contentRect.height).coerceIn(0f, 1f)
    val rightRatio = ((visibleOverlay.right - contentRect.left) / contentRect.width).coerceIn(0f, 1f)
    val bottomRatio = ((visibleOverlay.bottom - contentRect.top) / contentRect.height).coerceIn(0f, 1f)

    val left = (leftRatio * imageWidth).roundToInt().coerceIn(0, imageWidth)
    val top = (topRatio * imageHeight).roundToInt().coerceIn(0, imageHeight)
    val right = (rightRatio * imageWidth).roundToInt().coerceIn(0, imageWidth)
    val bottom = (bottomRatio * imageHeight).roundToInt().coerceIn(0, imageHeight)

    return ImageCropRect(left, top, right, bottom).takeIf { it.isValid }
}

internal fun previewCropFrame(
    transform: PreviewTransformSnapshot,
    aspect: Float?,
): CameraOverlayFrame? {
    if (!transform.isValid) return null
    val left = max(0f, transform.dx)
    val top = max(0f, transform.dy)
    val right = min(transform.viewWidth.toFloat(), transform.dx + transform.contentWidth)
    val bottom = min(transform.viewHeight.toFloat(), transform.dy + transform.contentHeight)
    val width = right - left
    val height = bottom - top
    if (width <= 0f || height <= 0f) return null
    if (aspect == null || aspect <= 0f) return CameraOverlayFrame(left, top, right, bottom)
    val frameWidth = if (width / height > aspect) height * aspect else width
    val frameHeight = if (width / height > aspect) height else width / aspect
    val centerX = (left + right) / 2f
    val centerY = (top + bottom) / 2f
    return CameraOverlayFrame(
        centerX - frameWidth / 2f,
        centerY - frameHeight / 2f,
        centerX + frameWidth / 2f,
        centerY + frameHeight / 2f,
    )
}

internal fun viewOverlayFrameProvider(
    textureView: TextureView,
    overlay: View,
): CameraOverlayFrameProvider = CameraOverlayFrameProvider {
    mapViewOverlayToTextureFrame(textureView, overlay)
}

internal fun mapOverlayFrameToImageCrop(
    textureView: TextureView,
    overlayFrame: CameraOverlayFrame?,
    imageWidth: Int,
    imageHeight: Int,
): Rect? =
    mapOverlayFrameToImageCrop(
        overlayFrame = overlayFrame,
        textureWidth = textureView.width,
        textureHeight = textureView.height,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )?.toAndroidRect()

internal fun mapOverlayFrameToImageCrop(
    textureView: TextureView,
    overlay: View,
    imageWidth: Int,
    imageHeight: Int,
): Rect? =
    mapOverlayFrameToImageCrop(
        textureView = textureView,
        overlayFrame = mapViewOverlayToTextureFrame(textureView, overlay),
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )

private fun mapViewOverlayToTextureFrame(
    textureView: TextureView,
    overlay: View,
): CameraOverlayFrame? {
    val textureLocation = IntArray(2)
    val overlayLocation = IntArray(2)
    textureView.getLocationOnScreen(textureLocation)
    overlay.getLocationOnScreen(overlayLocation)

    return CameraOverlayFrame(
        (overlayLocation[0] - textureLocation[0]).toFloat(),
        (overlayLocation[1] - textureLocation[1]).toFloat(),
        (overlayLocation[0] - textureLocation[0] + overlay.width).toFloat(),
        (overlayLocation[1] - textureLocation[1] + overlay.height).toFloat(),
    )
}

private fun ImageCropRect.toAndroidRect(): Rect =
    Rect(left, top, right, bottom)

private data class FloatCropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float
        get() = right - left

    val height: Float
        get() = bottom - top

    val isValid: Boolean
        get() = left.isFinite() &&
            top.isFinite() &&
            right.isFinite() &&
            bottom.isFinite() &&
            width > 0f &&
            height > 0f

    fun intersect(other: FloatCropRect): FloatCropRect? {
        val intersection = FloatCropRect(
            left = max(left, other.left),
            top = max(top, other.top),
            right = min(right, other.right),
            bottom = min(bottom, other.bottom),
        )
        return intersection.takeIf { it.isValid }
    }
}

private fun CameraOverlayFrame.toFloatCropRect(): FloatCropRect =
    FloatCropRect(left, top, right, bottom)
