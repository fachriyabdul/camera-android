package id.fichy.camera.core.api.config

data class FrameAnalysisConfig(
    val targetLongEdge: Int = 240,
    val maxFps: Int = 12,
    val format: AnalysisFormat = AnalysisFormat.Luma,
    val sharpness: Boolean = false,
) {
    internal val cameraLongEdge: Int
        get() = if (sharpness) maxOf(targetLongEdge, SHARPNESS_CAMERA_LONG_EDGE) else targetLongEdge

    init {
        require(targetLongEdge in 16..4096) { "targetLongEdge must be within 16..4096" }
        require(maxFps in 1..60) { "maxFps must be within 1..60" }
    }
}

private const val SHARPNESS_CAMERA_LONG_EDGE = 1280

enum class AnalysisFormat {
    Luma,
    Rgb,
}
