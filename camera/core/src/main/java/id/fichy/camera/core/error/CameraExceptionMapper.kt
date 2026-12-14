package id.fichy.camera.core.error

import id.fichy.camera.core.api.result.CameraError
import java.io.IOException

internal fun Throwable.toCameraError(fallback: CameraError): CameraError = when (this) {
    is SecurityException -> CameraError.PermissionDenied
    is IOException -> CameraError.StorageUnavailable
    is IllegalArgumentException -> CameraError.InvalidConfig
    is IllegalStateException -> fallback
    else -> CameraError.Unknown(this)
}
