package id.fichy.camera.document.quality

import android.graphics.Bitmap
import android.os.Build
import kotlin.math.roundToInt

data class DocumentPhotoQuality(
    val sharpness: Float?,
    val meanLuma: Float,
    val clippedShare: Float,
    val issues: Set<DocumentQualityIssue>,
) {
    val isAcceptable: Boolean
        get() = issues.isEmpty()
}

object DocumentPhotoInspector {

    fun inspect(bitmap: Bitmap): DocumentPhotoQuality {
        val (width, height) = inspectionSize(bitmap.width, bitmap.height)
        val scaled = if (width == bitmap.width && height == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val pixels = scaled.argbPixels()
        if (scaled !== bitmap) scaled.recycle()
        return inspectLuma(lumaOf(pixels), width, height)
    }

    internal fun inspectLuma(luma: ByteArray, width: Int, height: Int): DocumentPhotoQuality {
        var sum = 0L
        var clipped = 0
        for (value in luma) {
            val level = value.toInt() and 0xFF
            sum += level
            if (level >= DocumentQualityConfig.CLIPPED_LUMA) clipped++
        }
        val meanLuma = sum.toFloat() / luma.size
        val clippedShare = clipped.toFloat() / luma.size
        val sharpness = sharpnessOf(luma, width, height)
        val issues = buildSet {
            if (meanLuma < DocumentQualityConfig.MIN_MEAN_LUMA) add(DocumentQualityIssue.TooDark)
            if (clippedShare > DocumentQualityConfig.MAX_CLIPPED_SHARE) add(DocumentQualityIssue.TooBright)
            if (sharpness != null && sharpness < DocumentQualityConfig.MIN_PHOTO_SHARPNESS) add(DocumentQualityIssue.Blurry)
            if (minOf(width, height) < DocumentQualityConfig.MIN_SHORT_EDGE) add(DocumentQualityIssue.TooSmall)
        }
        return DocumentPhotoQuality(sharpness, meanLuma, clippedShare, issues)
    }

    private fun sharpnessOf(luma: ByteArray, width: Int, height: Int): Float? {
        val portrait = height >= width
        val columns = if (portrait) TILES_SHORT else TILES_LONG
        val rows = if (portrait) TILES_LONG else TILES_SHORT
        return photoEdgeSharpness(luma, width, height, columns, rows)
    }

    private const val TILES_SHORT = 12
    private const val TILES_LONG = 16
}

internal fun Bitmap.argbPixels(): IntArray {
    val readable = if (isHardware()) copy(Bitmap.Config.ARGB_8888, false) else this
    val pixels = IntArray(width * height)
    readable.getPixels(pixels, 0, width, 0, 0, width, height)
    if (readable !== this) readable.recycle()
    return pixels
}

private fun Bitmap.isHardware(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && config == Bitmap.Config.HARDWARE

internal fun inspectionSize(width: Int, height: Int): Pair<Int, Int> {
    val scale = minOf(1f, DocumentQualityConfig.INSPECTION_LONG_EDGE.toFloat() / maxOf(width, height))
    return maxOf(1, (width * scale).roundToInt()) to maxOf(1, (height * scale).roundToInt())
}

internal fun lumaOf(argb: IntArray): ByteArray = ByteArray(argb.size) {
    val pixel = argb[it]
    val red = (pixel shr 16) and 0xFF
    val green = (pixel shr 8) and 0xFF
    val blue = pixel and 0xFF
    ((299 * red + 587 * green + 114 * blue) / 1000).toByte()
}
