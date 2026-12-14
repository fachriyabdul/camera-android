package id.fichy.core.camera.error

import id.fichy.core.camera.api.result.CameraError
import id.fichy.core.storage.file.result.StorageError
import id.fichy.core.storage.file.result.StorageException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class CameraExceptionMapperTest {
    private val fallback = CameraError.RecordingStopFailed

    @Test
    fun invalidPathMapsToInvalidConfig() {
        assertEquals(
            CameraError.InvalidConfig,
            StorageException(StorageError.InvalidPath).toCameraError(fallback),
        )
    }

    @Test
    fun permissionDeniedAndNotFoundMapToStorageUnavailable() {
        assertEquals(
            CameraError.StorageUnavailable,
            StorageException(StorageError.PermissionDenied).toCameraError(fallback),
        )
        assertEquals(
            CameraError.StorageUnavailable,
            StorageException(StorageError.NotFound).toCameraError(fallback),
        )
    }

    @Test
    fun ioMapsToStorageUnavailable() {
        assertEquals(
            CameraError.StorageUnavailable,
            StorageException(StorageError.Io(IOException("x"))).toCameraError(fallback),
        )
    }
}
