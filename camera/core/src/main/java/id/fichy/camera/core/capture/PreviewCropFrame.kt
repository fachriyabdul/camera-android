package id.fichy.camera.core.capture

import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.preview.PreviewTransformSnapshot
import kotlin.math.max
import kotlin.math.min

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
