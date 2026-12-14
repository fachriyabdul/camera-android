package id.fichy.camera.core.api.media

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    init {
        require(left in 0f..1f && right in 0f..1f && top in 0f..1f && bottom in 0f..1f) {
            "coordinates must be within 0..1"
        }
        require(left < right && top < bottom) { "rect must not be empty" }
    }
}

