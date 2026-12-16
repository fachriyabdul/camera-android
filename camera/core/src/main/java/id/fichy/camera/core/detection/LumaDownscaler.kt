package id.fichy.camera.core.detection

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.SharpnessMap
import java.nio.ByteBuffer

internal object LumaDownscaler {

    fun uprightLuma(
        plane: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        targetLongEdge: Int,
        timestampMillis: Long,
        previewAspect: Float? = null,
    ): LumaFrame = upright(
        plane = plane,
        rowStride = rowStride,
        pixelStride = pixelStride,
        chromaU = null,
        chromaV = null,
        chromaRowStride = 0,
        chromaPixelStride = 0,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        targetLongEdge = targetLongEdge,
        timestampMillis = timestampMillis,
        previewAspect = previewAspect,
    )

    fun copyLumaPlane(
        plane: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int,
        into: ByteArray,
    ) {
        val source = plane.duplicate()
        for (y in 0 until height) {
            val rowStart = y * rowStride
            if (pixelStride == 1) {
                source.position(rowStart)
                source.get(into, y * width, width)
            } else {
                for (x in 0 until width) into[y * width + x] = source.get(rowStart + x * pixelStride)
            }
        }
    }

    fun boxDownscale(source: ByteArray, width: Int, height: Int, factor: Int, into: ByteArray) {
        val outWidth = width / factor
        val outHeight = height / factor
        val area = factor * factor
        if (factor == 2) {
            for (oy in 0 until outHeight) {
                val top = oy * 2 * width
                val bottom = top + width
                for (ox in 0 until outWidth) {
                    val left = ox * 2
                    val sum = (source[top + left].toInt() and 0xFF) + (source[top + left + 1].toInt() and 0xFF) +
                        (source[bottom + left].toInt() and 0xFF) + (source[bottom + left + 1].toInt() and 0xFF)
                    into[oy * outWidth + ox] = (sum shr 2).toByte()
                }
            }
            return
        }
        for (oy in 0 until outHeight) {
            for (ox in 0 until outWidth) {
                var sum = 0
                for (dy in 0 until factor) {
                    val rowStart = (oy * factor + dy) * width + ox * factor
                    for (dx in 0 until factor) sum += source[rowStart + dx].toInt() and 0xFF
                }
                into[oy * outWidth + ox] = (sum / area).toByte()
            }
        }
    }

    fun upright(
        plane: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        chromaU: ByteBuffer?,
        chromaV: ByteBuffer?,
        chromaRowStride: Int,
        chromaPixelStride: Int,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        targetLongEdge: Int,
        timestampMillis: Long,
        previewAspect: Float? = null,
        sharpness: SharpnessMap? = null,
    ): LumaFrame {
        val rotation = ((rotationDegrees % 360) + 360) % 360
        val swapped = rotation == 90 || rotation == 270
        val uprightWidth = if (swapped) height else width
        val uprightHeight = if (swapped) width else height
        val scale = minOf(1f, targetLongEdge.toFloat() / maxOf(uprightWidth, uprightHeight))
        val outWidth = maxOf(1, (uprightWidth * scale).toInt())
        val outHeight = maxOf(1, (uprightHeight * scale).toInt())
        val output = ByteArray(outWidth * outHeight)
        val withColor = chromaU != null && chromaV != null
        val argb = if (withColor) IntArray(outWidth * outHeight) else null

        for (oy in 0 until outHeight) {
            val uy = ((oy + 0.5f) / outHeight * uprightHeight).toInt().coerceIn(0, uprightHeight - 1)
            for (ox in 0 until outWidth) {
                val ux = ((ox + 0.5f) / outWidth * uprightWidth).toInt().coerceIn(0, uprightWidth - 1)
                val sx: Int
                val sy: Int
                when (rotation) {
                    90 -> {
                        sx = uy
                        sy = height - 1 - ux
                    }

                    180 -> {
                        sx = width - 1 - ux
                        sy = height - 1 - uy
                    }

                    270 -> {
                        sx = width - 1 - uy
                        sy = ux
                    }

                    else -> {
                        sx = ux
                        sy = uy
                    }
                }
                val luma = plane.get(sy * rowStride + sx * pixelStride)
                val index = oy * outWidth + ox
                output[index] = luma
                if (argb != null && chromaU != null && chromaV != null) {
                    val chromaIndex = (sy shr 1) * chromaRowStride + (sx shr 1) * chromaPixelStride
                    argb[index] = toArgb(
                        y = luma.toInt() and 0xFF,
                        u = (chromaU.get(chromaIndex).toInt() and 0xFF) - 128,
                        v = (chromaV.get(chromaIndex).toInt() and 0xFF) - 128,
                    )
                }
            }
        }

        return LumaFrame(
            width = outWidth,
            height = outHeight,
            luma = output,
            timestampMillis = timestampMillis,
            previewAspect = previewAspect ?: (uprightWidth.toFloat() / uprightHeight),
            argb = argb,
            sharpness = sharpness,
        )
    }

    private fun toArgb(y: Int, u: Int, v: Int): Int {
        val r = (y + ((359 * v) shr 8)).coerceIn(0, 255)
        val g = (y - ((88 * u + 183 * v) shr 8)).coerceIn(0, 255)
        val b = (y + ((454 * u) shr 8)).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
