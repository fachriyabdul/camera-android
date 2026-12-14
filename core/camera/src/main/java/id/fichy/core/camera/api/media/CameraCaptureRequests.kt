package id.fichy.core.camera.api.media

import id.fichy.core.camera.api.analysis.NormalizedQuad
import id.fichy.core.storage.file.model.StorageLocation

data class PhotoCaptureRequest(
    val displayName: String,
    val maxFileSizeKb: Long? = null,
    val metadata: CaptureMetadata = CaptureMetadata(),
    val location: StorageLocation = StorageLocation.Private.Cache,
    val directory: String? = null,
    val cropQuad: NormalizedQuad? = null,
) {
    init {
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(directory == null || directory.isNotBlank()) { "directory must not be blank when provided" }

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
    val location: StorageLocation = StorageLocation.Private.Cache,
    val directory: String? = null,
) {
    init {
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(directory == null || directory.isNotBlank()) { "directory must not be blank when provided" }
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
