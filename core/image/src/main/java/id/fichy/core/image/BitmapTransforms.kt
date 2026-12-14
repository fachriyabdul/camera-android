package id.fichy.core.image

import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream

fun Bitmap.scaledToMaxSide(maxSide: Int): Bitmap {
    val (targetWidth, targetHeight) = scaledSize(width, height, maxSide)
    return if (targetWidth == width && targetHeight == height) {
        this
    } else {
        Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
    }
}

fun Bitmap.rotated(degrees: Float): Bitmap =
    if (degrees == 0f) {
        this
    } else {
        Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(degrees) }, true)
    }

fun Bitmap.toJpegBytes(quality: Int): ByteArray =
    ByteArrayOutputStream().use { output ->
        compress(Bitmap.CompressFormat.JPEG, quality, output)
        output.toByteArray()
    }
