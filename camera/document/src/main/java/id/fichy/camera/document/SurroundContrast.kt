package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame
import kotlin.math.max
import kotlin.math.min

internal fun BrightComponent.surroundContrast(frame: LumaFrame, margin: Int): Float {
    val left = max(0, minX - margin)
    val top = max(0, minY - margin)
    val right = min(frame.width - 1, maxX + margin)
    val bottom = min(frame.height - 1, maxY + margin)
    var ringSum = 0L
    var ringCount = 0
    for (y in top..bottom) for (x in left..right) {
        if (x in minX..maxX && y in minY..maxY) continue
        ringSum += frame.luma[y * frame.width + x].toInt() and 0xFF
        ringCount++
    }
    if (ringCount == 0) return 0f
    return lumaSum.toFloat() / pixelCount - ringSum.toFloat() / ringCount
}
