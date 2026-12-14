package id.fichy.core.camera.detection

import id.fichy.core.camera.api.analysis.LumaFrame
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
    ): LumaFrame {
        val rotation = ((rotationDegrees % 360) + 360) % 360
        val swapped = rotation == 90 || rotation == 270
        val uprightWidth = if (swapped) height else width
        val uprightHeight = if (swapped) width else height
        val scale = minOf(1f, targetLongEdge.toFloat() / maxOf(uprightWidth, uprightHeight))
        val outWidth = maxOf(1, (uprightWidth * scale).toInt())
        val outHeight = maxOf(1, (uprightHeight * scale).toInt())
        val output = ByteArray(outWidth * outHeight)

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
                output[oy * outWidth + ox] = plane.get(sy * rowStride + sx * pixelStride)
            }
        }

        return LumaFrame(
            width = outWidth,
            height = outHeight,
            luma = output,
            timestampMillis = timestampMillis,
            previewAspect = previewAspect ?: (uprightWidth.toFloat() / uprightHeight),
        )
    }
}
