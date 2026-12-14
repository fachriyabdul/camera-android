package id.fichy.core.camera.error

import id.fichy.core.camera.api.result.CameraError
import id.fichy.core.storage.file.result.StorageError
import id.fichy.core.storage.file.result.StorageException
import java.io.IOException

internal fun Throwable.toCameraError(fallback: CameraError): CameraError = when (this) {
    is SecurityException -> CameraError.PermissionDenied
    is StorageException -> when (error) {
        StorageError.InvalidPath -> CameraError.InvalidConfig
        else -> CameraError.StorageUnavailable
    }
    is IOException -> CameraError.StorageUnavailable
    is IllegalArgumentException -> CameraError.InvalidConfig
    is IllegalStateException -> fallback
    else -> CameraError.Unknown(this)
}
