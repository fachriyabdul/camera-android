package id.fichy.core.camera.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException

internal object ImageCompressor {

    fun compressToUri(
        context: Context,
        bitmap: Bitmap,
        outputUri: Uri,
        quality: Int,
        maxSizeKb: Long?,
    ): Result<Unit> = runCatching {
        val bytes = compressedBytes(bitmap, quality, maxSizeKb)
        val output = context.contentResolver.openOutputStream(outputUri, "wt")
            ?: throw IOException("Cannot open output stream")
        output.use { it.write(bytes) }
    }

    internal fun compressedBytes(bitmap: Bitmap, quality: Int, maxSizeKb: Long?): ByteArray {
        var currentQuality = quality.coerceIn(MINIMUM_QUALITY, MAXIMUM_QUALITY)
        var bytes = encode(bitmap, currentQuality)
        if (maxSizeKb == null) return bytes
        val limitBytes = maxSizeKb * BYTES_PER_KB
        while (bytes.size > limitBytes && currentQuality > MINIMUM_QUALITY) {
            currentQuality = (currentQuality - QUALITY_STEP).coerceAtLeast(MINIMUM_QUALITY)
            bytes = encode(bitmap, currentQuality)
        }
        if (bytes.size > limitBytes) {
            throw IOException("Image exceeds $maxSizeKb KB at minimum quality")
        }
        return bytes
    }

    private fun encode(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            output.toByteArray()
        }

    private const val MINIMUM_QUALITY = 40
    private const val MAXIMUM_QUALITY = 100
    private const val QUALITY_STEP = 5
    private const val BYTES_PER_KB = 1024L
}
