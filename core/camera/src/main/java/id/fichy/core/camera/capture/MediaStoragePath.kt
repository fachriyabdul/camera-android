package id.fichy.core.camera.capture

import id.fichy.core.storage.file.model.StorageLocation
import id.fichy.core.storage.file.model.StoragePath
import id.fichy.core.storage.file.result.getOrThrow

internal const val DEFAULT_PRIVATE_CAMERA_DIRECTORY = "${StoragePath.APP_DIRECTORY}/camera"

internal fun mediaStoragePath(
    location: StorageLocation,
    directory: String?,
    displayName: String,
): StoragePath {
    val folder = directory ?: DEFAULT_PRIVATE_CAMERA_DIRECTORY.takeIf { location is StorageLocation.Private }
    return StoragePath.of(if (folder == null) displayName else "$folder/$displayName").getOrThrow()
}
