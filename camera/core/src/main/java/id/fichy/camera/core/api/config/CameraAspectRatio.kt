package id.fichy.camera.core.api.config

sealed interface CameraAspectRatio {

    data object Ratio3x4 : CameraAspectRatio

    data object Ratio9x16 : CameraAspectRatio

    data class Custom(
        val width: Int,
        val height: Int,
    ) : CameraAspectRatio {
        init {
            require(width > 0) { "width must be greater than 0" }
            require(height > 0) { "height must be greater than 0" }
        }
    }
}
