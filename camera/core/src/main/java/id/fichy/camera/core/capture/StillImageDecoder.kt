package id.fichy.camera.core.capture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.Image
import java.nio.ByteBuffer

private const val MAX_SAMPLE_SIZE = 4

internal fun Image.readBytesAndClose(): ByteArray {
    val buf: ByteBuffer = planes[0].buffer
    val bytes = ByteArray(buf.remaining())
    buf.get(bytes)
    close()
    return bytes
}

internal fun decodeJpeg(bytes: ByteArray): Bitmap? {
    var sample = 1
    while (sample <= MAX_SAMPLE_SIZE) {
        try {
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: OutOfMemoryError) {
            sample *= 2
        }
    }
    return null
}
