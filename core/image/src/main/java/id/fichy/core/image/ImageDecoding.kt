package id.fichy.core.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import java.io.IOException
import java.io.InputStream

fun decodeSampledBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap {
    val resolver = context.contentResolver

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
    boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not an image: $uri")

    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSide)
    }
    val stream = resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
    return try {
        stream.use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Cannot decode $uri")
    } catch (outOfMemory: OutOfMemoryError) {
        throw IOException("Image too large to decode: $uri", outOfMemory)
    }
}

fun exifRotationDegrees(input: InputStream): Float = try {
    when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
} catch (unreadable: IOException) {
    0f
}
