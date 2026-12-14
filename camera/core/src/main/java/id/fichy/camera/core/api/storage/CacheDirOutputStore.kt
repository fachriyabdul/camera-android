package id.fichy.camera.core.api.storage

import android.content.Context
import android.net.Uri
import id.fichy.camera.core.api.media.CapturedMedia
import java.io.File
import java.io.IOException

/** Default store: writes into `<cacheDir>/<directoryName>`. */
class CacheDirOutputStore(
    context: Context,
    directoryName: String = "camera",
) : CameraOutputStore {

    private val root = File(context.applicationContext.cacheDir, directoryName)

    override fun create(displayName: String, mimeType: String): PendingCameraOutput {
        require(displayName.isNotBlank() && displayName != "." && displayName != ".." &&
            File(displayName).name == displayName) { "displayName must be a plain file name" }
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot create output directory")
        val part = File(root, "$displayName.part")
        if (!part.exists() && !part.createNewFile()) throw IOException("Cannot create output file")
        return Pending(part, File(root, displayName), mimeType)
    }

    private class Pending(
        private val part: File,
        private val target: File,
        private val mimeType: String,
    ) : PendingCameraOutput {
        override val uri: Uri = Uri.fromFile(part)

        override fun commit(): CapturedMedia {
            if (!part.exists()) throw IOException("Pending output is gone")
            if (target.exists() && !target.delete()) throw IOException("Cannot replace existing output")
            if (!part.renameTo(target)) throw IOException("Cannot finalize output")
            return CapturedMedia(Uri.fromFile(target), target.name, mimeType, target.length())
        }

        override fun abort() {
            part.delete()
        }
    }
}
