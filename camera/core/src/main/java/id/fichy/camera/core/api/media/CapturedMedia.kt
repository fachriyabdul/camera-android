package id.fichy.camera.core.api.media

import android.net.Uri

data class CaptureMetadata(
    val displayName: String? = null,
    val mimeType: String? = null,
)

data class CapturedMedia(
    val uri: Uri,
    val displayName: String,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null,
)
