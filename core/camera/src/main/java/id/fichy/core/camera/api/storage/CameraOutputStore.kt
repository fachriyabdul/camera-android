package id.fichy.core.camera.api.storage

import android.net.Uri
import id.fichy.core.camera.api.media.CapturedMedia

/**
 * Where captured photos and videos are written. The camera never decides the location;
 * the consumer does by supplying an implementation.
 *
 * Methods are blocking and are called off the main thread. Throw [java.io.IOException]
 * (or [SecurityException]) on failure; the engine maps it to a `CameraError`.
 */
interface CameraOutputStore {
    fun create(displayName: String, mimeType: String): PendingCameraOutput
}

interface PendingCameraOutput {
    /** Writable Uri the camera streams into (opened with `ContentResolver` in mode "w"/"wt"). */
    val uri: Uri

    /** Finalizes the output. [CapturedMedia.durationMs] is filled in by the camera. */
    fun commit(): CapturedMedia

    /** Discards the output. Must be safe to call after a failed [commit]. */
    fun abort()
}
