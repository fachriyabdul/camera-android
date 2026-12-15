package id.fichy.camera.document.ml

import java.nio.FloatBuffer

internal fun bgrTensor(argb: IntArray, width: Int, height: Int, size: Int): FloatBuffer {
    val plane = size * size
    val buffer = FloatBuffer.allocate(3 * plane)
    for (y in 0 until size) {
        val fy = (y + 0.5f) * height / size - 0.5f
        val y0 = fy.toInt().coerceIn(0, height - 1)
        val y1 = (y0 + 1).coerceAtMost(height - 1)
        val wy = (fy - y0).coerceIn(0f, 1f)
        for (x in 0 until size) {
            val fx = (x + 0.5f) * width / size - 0.5f
            val x0 = fx.toInt().coerceIn(0, width - 1)
            val x1 = (x0 + 1).coerceAtMost(width - 1)
            val wx = (fx - x0).coerceIn(0f, 1f)
            val index = y * size + x
            buffer.put(index, sample(argb, width, x0, x1, y0, y1, wx, wy, shift = 0))
            buffer.put(plane + index, sample(argb, width, x0, x1, y0, y1, wx, wy, shift = 8))
            buffer.put(2 * plane + index, sample(argb, width, x0, x1, y0, y1, wx, wy, shift = 16))
        }
    }
    return buffer
}

private fun sample(
    argb: IntArray,
    width: Int,
    x0: Int,
    x1: Int,
    y0: Int,
    y1: Int,
    wx: Float,
    wy: Float,
    shift: Int,
): Float {
    fun channel(x: Int, y: Int) = ((argb[y * width + x] shr shift) and 0xFF).toFloat()
    val top = channel(x0, y0) * (1f - wx) + channel(x1, y0) * wx
    val bottom = channel(x0, y1) * (1f - wx) + channel(x1, y1) * wx
    return (top * (1f - wy) + bottom * wy) / 255f
}
