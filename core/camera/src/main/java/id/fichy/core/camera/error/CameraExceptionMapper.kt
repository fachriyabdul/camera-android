package id.fichy.core.camera.error

import id.fichy.core.camera.api.result.CameraError
import java.io.IOException

internal fun Throwable.toCameraError(fallback: CameraError): CameraError = when (this) {
    is SecurityException -> CameraError.PermissionDenied
    is IOException -> CameraError.StorageUnavailable
    is IllegalArgumentException -> CameraError.InvalidConfig
    is IllegalStateException -> fallback
    else -> CameraError.Unknown(this)
}
