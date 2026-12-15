package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame

internal fun largestBrightComponent(frame: LumaFrame, threshold: Int): BrightComponent? {
    val width = frame.width
    val height = frame.height
    val visited = BooleanArray(width * height)
    val stack = IntArray(width * height)
    var best: BrightComponent? = null

    for (start in 0 until width * height) {
        if (visited[start] || frame.luma[start].toInt() and 0xFF <= threshold) continue
        val component = floodFill(frame, threshold, start, visited, stack)
        if (best == null || component.pixelCount > best.pixelCount) best = component
    }
    return best
}

private fun floodFill(
    frame: LumaFrame,
    threshold: Int,
    start: Int,
    visited: BooleanArray,
    stack: IntArray,
): BrightComponent {
    val width = frame.width
    val height = frame.height
    val component = BrightComponent()
    var top = 0
    stack[top++] = start
    visited[start] = true

    while (top > 0) {
        val index = stack[--top]
        val x = index % width
        val y = index / width
        component.add(x, y)

        if (x > 0) top = push(frame, threshold, index - 1, visited, stack, top)
        if (x < width - 1) top = push(frame, threshold, index + 1, visited, stack, top)
        if (y > 0) top = push(frame, threshold, index - width, visited, stack, top)
        if (y < height - 1) top = push(frame, threshold, index + width, visited, stack, top)
    }
    return component
}

private fun push(
    frame: LumaFrame,
    threshold: Int,
    index: Int,
    visited: BooleanArray,
    stack: IntArray,
    top: Int,
): Int {
    if (visited[index] || frame.luma[index].toInt() and 0xFF <= threshold) return top
    visited[index] = true
    stack[top] = index
    return top + 1
}
