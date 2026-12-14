package id.fichy.camera.core.api.storage

import android.net.Uri
import id.fichy.camera.core.api.media.CapturedMedia

interface CameraOutputStore {
    fun create(displayName: String, mimeType: String): PendingCameraOutput
}

interface PendingCameraOutput {

    val uri: Uri

    fun commit(): CapturedMedia

    fun abort()
}

