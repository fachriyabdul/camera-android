package id.fichy.core.storage.file.model

import android.net.Uri

data class StoredFile(
    val uri: Uri,
    val path: StoragePath,
    val sizeBytes: Long,
)
