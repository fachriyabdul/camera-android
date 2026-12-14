package id.fichy.core.image

import kotlin.math.max
import kotlin.math.roundToInt

fun scaledSize(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
    val longest = max(width, height)
    if (longest <= maxSide) return width to height
    val scale = maxSide.toFloat() / longest
    return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
}

fun sampleSizeFor(width: Int, height: Int, maxSide: Int): Int {
    var sampleSize = 1
    while (max(width, height) / (sampleSize * 2) >= maxSide) sampleSize *= 2
    return sampleSize
}
