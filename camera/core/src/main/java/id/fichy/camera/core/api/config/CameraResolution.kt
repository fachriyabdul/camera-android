package id.fichy.camera.core.api.config

import kotlin.math.min

data class CameraResolutionSize(
    val width: Int,
    val height: Int,
) {
    init {
        require(width > 0) { "width must be greater than 0" }
        require(height > 0) { "height must be greater than 0" }
    }

    val shortEdge: Int
        get() = min(width, height)

    val area: Long
        get() = width.toLong() * height.toLong()
}

enum class CameraResolutionPreset(
    val shortEdge: Int,
) {
    P360(360),
    P480(480),
    Hd720(720),
    Fhd1080(1080),
    K2(2048),
    Uhd4K(2160),
}

sealed interface CameraResolutionPreference {

    data object Auto : CameraResolutionPreference

    data object Lowest : CameraResolutionPreference

    data object Highest : CameraResolutionPreference

    data class Preset(
        val preset: CameraResolutionPreset,
    ) : CameraResolutionPreference
}

data class CameraResolutionOption(
    val preference: CameraResolutionPreference,
    val size: CameraResolutionSize,
)

data class CameraResolutionCapabilities(
    val photoOptions: List<CameraResolutionOption> = emptyList(),
    val videoOptions: List<CameraResolutionOption> = emptyList(),
)

data class CameraResolvedStreamSizes(
    val preview: CameraResolutionSize? = null,
    val photo: CameraResolutionSize? = null,
    val video: CameraResolutionSize? = null,
)
