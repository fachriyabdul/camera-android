package id.fichy.camera.document.quality

import kotlin.math.abs

private const val MIN_TILE_PIXELS = 50
private const val MIN_TILE_CONTRAST = 60
private const val LOW_PERCENTILE = 0.02f
private const val HIGH_PERCENTILE = 0.98f
private const val LUMA_LEVELS = 256

internal fun photoEdgeSharpness(luma: ByteArray, width: Int, height: Int, columns: Int, rows: Int): Float? {
    val scores = ArrayList<Float>(columns * rows)
    val lumaHistogram = IntArray(LUMA_LEVELS)
    val horizontalHistogram = IntArray(LUMA_LEVELS)
    val verticalHistogram = IntArray(LUMA_LEVELS)
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            val left = column * width / columns
            val right = minOf((column + 1) * width / columns, width - 1)
            val top = row * height / rows
            val bottom = minOf((row + 1) * height / rows, height - 1)
            lumaHistogram.fill(0)
            horizontalHistogram.fill(0)
            verticalHistogram.fill(0)
            var count = 0
            for (y in top until bottom) {
                for (x in left until right) {
                    val here = luma[y * width + x].toInt() and 0xFF
                    val dx = abs((luma[y * width + x + 1].toInt() and 0xFF) - here)
                    val dy = abs((luma[(y + 1) * width + x].toInt() and 0xFF) - here)
                    lumaHistogram[here]++
                    horizontalHistogram[dx]++
                    verticalHistogram[dy]++
                    count++
                }
            }
            if (count < MIN_TILE_PIXELS) continue
            val contrast = percentile(lumaHistogram, count, HIGH_PERCENTILE) - percentile(lumaHistogram, count, LOW_PERCENTILE)
            if (contrast < MIN_TILE_CONTRAST) continue
            val horizontal = percentile(horizontalHistogram, count, HIGH_PERCENTILE)
            val vertical = percentile(verticalHistogram, count, HIGH_PERCENTILE)
            scores.add(minOf(horizontal, vertical).toFloat() / contrast)
        }
    }
    if (scores.isEmpty()) return null
    scores.sort()
    return scores[scores.size / 2]
}

private fun percentile(histogram: IntArray, count: Int, fraction: Float): Int {
    val target = minOf(count - 1, (fraction * count).toInt())
    var seen = 0
    for (level in histogram.indices) {
        seen += histogram[level]
        if (seen > target) return level
    }
    return histogram.lastIndex
}
