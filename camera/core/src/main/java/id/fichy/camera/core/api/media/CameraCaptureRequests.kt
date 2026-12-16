package id.fichy.camera.core.api.media

import id.fichy.camera.core.api.analysis.NormalizedQuad

data class PhotoCaptureRequest(
    val displayName: String,
    val maxFileSizeKb: Long? = null,
    val metadata: CaptureMetadata = CaptureMetadata(),
    val cropQuad: NormalizedQuad? = null,
    val limitMotionBlur: Boolean = false,
    val source: PhotoSource = PhotoSource.FullProcessing,
) {
    init {
        require(displayName.isNotBlank()) { "displayName must not be blank" }

        if (maxFileSizeKb != null) {
            require(maxFileSizeKb > 0) {
                "maxFileSizeKb must be greater than 0 when provided"
            }
        }
    }
}

data class VideoRecordingRequest(
    val displayName: String,
    val frameRate: Int = 30,
    val bitrate: RecordingBitrate = RecordingBitrate.Auto,
    val maxDurationMs: Long? = null,
    val maxFileSizeKb: Long? = null,
    val metadata: CaptureMetadata = CaptureMetadata(),
) {
    init {
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(frameRate > 0) { "frameRate must be greater than 0" }

        if (maxDurationMs != null) {
            require(maxDurationMs > 0) {
                "maxDurationMs must be greater than 0 when provided"
            }
        }

        if (maxFileSizeKb != null) {
            require(maxFileSizeKb > 0) {
                "maxFileSizeKb must be greater than 0 when provided"
            }
        }
    }
}

sealed interface RecordingBitrate {

    data object Auto : RecordingBitrate

    data class Fixed(
        val bitsPerSecond: Int,
    ) : RecordingBitrate {
        init {
            require(bitsPerSecond > 0) {
                "bitsPerSecond must be greater than 0"
            }
        }
    }
}
