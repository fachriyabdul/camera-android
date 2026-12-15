package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame

internal fun brightMask(frame: LumaFrame, threshold: Int, closeRadius: Int, openRadius: Int): BooleanArray {
    val width = frame.width
    val height = frame.height
    var mask = BooleanArray(width * height) { frame.luma[it].toInt() and 0xFF > threshold }
    if (closeRadius > 0) mask = erode(dilate(mask, width, height, closeRadius), width, height, closeRadius)
    if (openRadius > 0) mask = dilate(erode(mask, width, height, openRadius), width, height, openRadius)
    return mask
}

private fun dilate(source: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray =
    window(window(source, width, height, radius, horizontal = true, target = true), width, height, radius, horizontal = false, target = true)

private fun erode(source: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray =
    window(window(source, width, height, radius, horizontal = true, target = false), width, height, radius, horizontal = false, target = false)

private fun window(
    source: BooleanArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean,
    target: Boolean,
): BooleanArray {
    val output = BooleanArray(source.size)
    val lineLength = if (horizontal) width else height
    val lineCount = if (horizontal) height else width
    val prefix = IntArray(lineLength + 1)
    for (line in 0 until lineCount) {
        for (i in 0 until lineLength) {
            val index = if (horizontal) line * width + i else i * width + line
            prefix[i + 1] = prefix[i] + if (source[index] == target) 1 else 0
        }
        for (i in 0 until lineLength) {
            val hits = prefix[minOf(lineLength, i + radius + 1)] - prefix[maxOf(0, i - radius)]
            val index = if (horizontal) line * width + i else i * width + line
            output[index] = if (target) hits > 0 else hits == 0
        }
    }
    return output
}
