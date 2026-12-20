package id.fichy.camera.document.ml

import android.graphics.Bitmap
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.document.quality.argbPixels
import id.fichy.camera.document.quality.lumaOf
import kotlin.math.roundToInt

internal fun frameOf(bitmap: Bitmap): LumaFrame {
    val input = shrunkToModelInput(bitmap)
    val width = input.width
    val height = input.height
    val argb = input.argbPixels()
    if (input !== bitmap) input.recycle()
    return LumaFrame(
        width = width,
        height = height,
        luma = lumaOf(argb),
        timestampMillis = 0L,
        previewAspect = width.toFloat() / height,
        argb = argb,
    )
}

private fun shrunkToModelInput(bitmap: Bitmap): Bitmap {
    var current = bitmap
    while (maxOf(current.width, current.height) > DocumentMlConfig.INPUT_SIZE) {
        val longEdge = maxOf(current.width, current.height)
        val scale = maxOf(0.5f, DocumentMlConfig.INPUT_SIZE.toFloat() / longEdge)
        val next = Bitmap.createScaledBitmap(
            current,
            maxOf(1, (current.width * scale).roundToInt()),
            maxOf(1, (current.height * scale).roundToInt()),
            true,
        )
        if (current !== bitmap) current.recycle()
        current = next
    }
    return current
}
