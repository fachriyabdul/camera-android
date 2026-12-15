package id.fichy.camera.samples

import android.content.Context
import java.io.File

data class CapturedFile(val file: File) {
    val isVideo: Boolean
        get() = file.extension.equals("mp4", ignoreCase = true)
}

internal fun listCapturedFiles(context: Context): List<CapturedFile> =
    File(context.cacheDir, "camera")
        .listFiles { f -> f.isFile && (f.extension == "jpg" || f.extension == "mp4") }
        .orEmpty()
        .sortedByDescending { it.lastModified() }
        .map(::CapturedFile)
