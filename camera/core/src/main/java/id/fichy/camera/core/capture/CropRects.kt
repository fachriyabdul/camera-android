package id.fichy.camera.core.capture

import android.graphics.Rect
import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import kotlin.math.max
import kotlin.math.min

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

    fun toAndroidRect(): Rect = Rect(left, top, right, bottom)
}

internal data class FloatCropRect(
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

internal fun CameraOverlayFrame.toFloatCropRect(): FloatCropRect =
    FloatCropRect(left, top, right, bottom)
