package id.fichy.camera.samples

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import java.io.File
import kotlin.math.max

internal fun decodeSampled(file: File, maxEdge: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun videoFrame(file: File, maxEdge: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.path)
        val frame = retriever.getFrameAtTime(0) ?: return null
        val scale = maxEdge.toFloat() / max(frame.width, frame.height)
        if (scale >= 1f) frame else Bitmap.createScaledBitmap(
            frame,
            (frame.width * scale).toInt(),
            (frame.height * scale).toInt(),
            true,
        )
    } catch (_: Exception) {
        null
    } finally {
        retriever.release()
    }
}

internal fun loadBitmap(item: CapturedFile, maxEdge: Int): Bitmap? =
    if (item.isVideo) videoFrame(item.file, maxEdge) else decodeSampled(item.file, maxEdge)
