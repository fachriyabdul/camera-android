package id.fichy.camera.core.capture

import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.preview.PreviewTransformSnapshot
import kotlin.math.roundToInt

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

    fun ratio(value: Float, origin: Float, extent: Float): Float =
        ((value - origin) / extent).coerceIn(0f, 1f)

    fun pixel(ratio: Float, size: Int): Int = (ratio * size).roundToInt().coerceIn(0, size)

    return ImageCropRect(
        left = pixel(ratio(visibleOverlay.left, contentRect.left, contentRect.width), imageWidth),
        top = pixel(ratio(visibleOverlay.top, contentRect.top, contentRect.height), imageHeight),
        right = pixel(ratio(visibleOverlay.right, contentRect.left, contentRect.width), imageWidth),
        bottom = pixel(ratio(visibleOverlay.bottom, contentRect.top, contentRect.height), imageHeight),
    ).takeIf { it.isValid }
}
