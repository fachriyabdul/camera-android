package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame

internal fun brightMask(frame: LumaFrame, threshold: Int, openRadius: Int): BooleanArray {
    val mask = BooleanArray(frame.width * frame.height) { frame.luma[it].toInt() and 0xFF > threshold }
    if (openRadius <= 0) return mask
    val eroded = slide(mask, frame.width, frame.height, openRadius, keepOutside = true) { window -> window.all { it } }
    return slide(eroded, frame.width, frame.height, openRadius, keepOutside = false) { window -> window.any { it } }
}

private fun slide(
    source: BooleanArray,
    width: Int,
    height: Int,
    radius: Int,
    keepOutside: Boolean,
    combine: (Sequence<Boolean>) -> Boolean,
): BooleanArray {
    fun pass(input: BooleanArray, horizontal: Boolean): BooleanArray {
        val output = BooleanArray(input.size)
        for (y in 0 until height) for (x in 0 until width) {
            output[y * width + x] = combine(
                (-radius..radius).asSequence().map { offset ->
                    val nx = if (horizontal) x + offset else x
                    val ny = if (horizontal) y else y + offset
                    if (nx !in 0 until width || ny !in 0 until height) keepOutside else input[ny * width + nx]
                },
            )
        }
        return output
    }
    return pass(pass(source, horizontal = true), horizontal = false)
}
