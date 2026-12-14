package id.fichy.core.storage.file.model

data class FileTarget(
    val location: StorageLocation,
    val path: StoragePath,
    val mimeType: String,
)
