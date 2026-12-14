package id.fichy.core.image

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class JpegImageEncoder(
    private val context: Context,
) {
    suspend fun encode(imageUri: String, maxSide: Int, quality: Int): ByteArray = withContext(Dispatchers.IO) {
        val uri = Uri.parse(imageUri)
        val decoded = decodeSampledBitmap(context, uri, maxSide)
        val rotation = context.contentResolver.openInputStream(uri)?.use(::exifRotationDegrees) ?: 0f
        decoded.scaledToMaxSide(maxSide).rotated(rotation).toJpegBytes(quality)
    }
}
