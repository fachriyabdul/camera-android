package id.fichy.camera.core.api.config

data class FrameGrabConfig(
    val longEdge: Int = 1920,
    val bufferFrames: Int = 5,
    val limitMotionBlur: Boolean = false,
) {
    init {
        require(longEdge in 640..4096) { "longEdge must be within 640..4096" }
        require(bufferFrames in 1..10) { "bufferFrames must be within 1..10" }
    }
}
