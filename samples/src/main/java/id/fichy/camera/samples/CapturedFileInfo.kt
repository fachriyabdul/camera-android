package id.fichy.camera.samples

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever

internal fun describe(item: CapturedFile): String {
    val sizeKb = item.file.length() / 1024
    if (!item.isVideo) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(item.file.path, bounds)
        return "${bounds.outWidth}x${bounds.outHeight} · $sizeKb KB"
    }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(item.file.path)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val seconds = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000.0
        "${width}x${height} · ${"%.1f".format(seconds)} s · $sizeKb KB"
    } catch (_: Exception) {
        "$sizeKb KB"
    } finally {
        retriever.release()
    }
}
