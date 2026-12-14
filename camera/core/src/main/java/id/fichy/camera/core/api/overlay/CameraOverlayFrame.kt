package id.fichy.camera.core.api.overlay

data class CameraOverlayFrame(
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
}

fun interface CameraOverlayFrameProvider {
    fun currentFrame(): CameraOverlayFrame?
}
