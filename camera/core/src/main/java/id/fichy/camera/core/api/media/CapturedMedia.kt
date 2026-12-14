package id.fichy.camera.core.api.media

import android.net.Uri

data class CaptureMetadata(
    @Deprecated("Ignored. The file name is the displayName of the request.")
    val displayName: String? = null,
    @Deprecated("Ignored. The mime type always describes the encoded file.")
    val mimeType: String? = null,
)

data class CapturedMedia(
    val uri: Uri,
    val displayName: String,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null,

    val visibleRegion: NormalizedRect? = null,
)

