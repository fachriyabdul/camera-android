package id.fichy.core.camera.detection

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import id.fichy.core.camera.api.analysis.NormalizedPoint
import id.fichy.core.camera.api.analysis.NormalizedQuad
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

internal data class CropSize(
    val width: Int,
    val height: Int,
)

internal object PerspectiveCropper {

    private const val MAX_LONG_EDGE = 2400
    private const val MIN_EDGE = 16

    fun outputSize(quad: NormalizedQuad, imageWidth: Int, imageHeight: Int): CropSize? {
        fun length(a: NormalizedPoint, b: NormalizedPoint): Float =
            hypot((a.x - b.x) * imageWidth, (a.y - b.y) * imageHeight)

        val width = (length(quad.topLeft, quad.topRight) + length(quad.bottomLeft, quad.bottomRight)) / 2f
        val height = (length(quad.topLeft, quad.bottomLeft) + length(quad.topRight, quad.bottomRight)) / 2f
        val longEdge = max(width, height)
        if (!longEdge.isFinite() || longEdge <= 0f) return null

        val scale = if (longEdge > MAX_LONG_EDGE) MAX_LONG_EDGE / longEdge else 1f
        val outWidth = (width * scale).roundToInt()
        val outHeight = (height * scale).roundToInt()
        if (outWidth < MIN_EDGE || outHeight < MIN_EDGE) return null
        return CropSize(outWidth, outHeight)
    }

    fun crop(source: Bitmap, quad: NormalizedQuad): Bitmap? {
        val size = outputSize(quad, source.width, source.height) ?: return null
        val sourcePoints = quad.points.flatMap { point ->
            listOf(
                (point.x * source.width).coerceIn(0f, source.width.toFloat()),
                (point.y * source.height).coerceIn(0f, source.height.toFloat()),
            )
        }.toFloatArray()
        val destinationPoints = floatArrayOf(
            0f, 0f,
            size.width.toFloat(), 0f,
            size.width.toFloat(), size.height.toFloat(),
            0f, size.height.toFloat(),
        )
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(sourcePoints, 0, destinationPoints, 0, 4)) return null

        return try {
            val output = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            Canvas(output).drawBitmap(source, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
            output
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}
