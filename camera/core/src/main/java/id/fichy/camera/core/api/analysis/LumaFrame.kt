package id.fichy.camera.core.api.analysis

class LumaFrame(
    val width: Int,
    val height: Int,
    val luma: ByteArray,
    val timestampMillis: Long,
    val previewAspect: Float,
    val argb: IntArray? = null,
    val sharpness: SharpnessMap? = null,
) {
    init {
        require(width > 0 && height > 0) { "frame size must be positive" }
        require(luma.size == width * height) { "luma size must equal width * height" }
        require(previewAspect > 0f) { "previewAspect must be positive" }
        require(argb == null || argb.size == width * height) { "argb size must equal width * height" }
    }

    fun lumaAt(x: Int, y: Int): Int = luma[y * width + x].toInt() and 0xFF
}
