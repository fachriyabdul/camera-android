package id.fichy.camera.core.error

import id.fichy.camera.core.api.result.CameraError
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class CameraExceptionMapperTest {
    private val fallback = CameraError.RecordingStopFailed

    @Test
    fun ioMapsToStorageUnavailable() {
        assertEquals(CameraError.StorageUnavailable, IOException("x").toCameraError(fallback))
    }

    @Test
    fun securityMapsToPermissionDenied() {
        assertEquals(CameraError.PermissionDenied, SecurityException().toCameraError(fallback))
    }

    @Test
    fun illegalArgumentMapsToInvalidConfig() {
        assertEquals(CameraError.InvalidConfig, IllegalArgumentException().toCameraError(fallback))
    }
}
