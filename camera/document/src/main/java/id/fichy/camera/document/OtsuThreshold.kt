package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame

private const val OTSU_LEVELS = 256

internal fun otsuThreshold(frame: LumaFrame, minContrast: Int): Int? {
    val histogram = IntArray(OTSU_LEVELS)
    for (value in frame.luma) histogram[value.toInt() and 0xFF]++
    val total = frame.luma.size.toLong()
    var weightedSum = 0L
    for (level in 0 until OTSU_LEVELS) weightedSum += level.toLong() * histogram[level]

    var backgroundCount = 0L
    var backgroundSum = 0L
    var bestVariance = -1.0
    var bestThreshold = -1
    var bestContrast = 0.0
    for (level in 0 until OTSU_LEVELS) {
        backgroundCount += histogram[level]
        if (backgroundCount == 0L) continue
        val foregroundCount = total - backgroundCount
        if (foregroundCount == 0L) break
        backgroundSum += level.toLong() * histogram[level]
        val backgroundMean = backgroundSum.toDouble() / backgroundCount
        val foregroundMean = (weightedSum - backgroundSum).toDouble() / foregroundCount
        val difference = foregroundMean - backgroundMean
        val variance = backgroundCount.toDouble() * foregroundCount * difference * difference
        if (variance > bestVariance) {
            bestVariance = variance
            bestThreshold = level
            bestContrast = difference
        }
    }
    return bestThreshold.takeIf { it >= 0 && bestContrast >= minContrast }
}
