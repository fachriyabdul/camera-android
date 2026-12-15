package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame

internal fun brightComponents(frame: LumaFrame, mask: BooleanArray): List<BrightComponent> {
    val width = frame.width
    val height = frame.height
    val visited = BooleanArray(width * height)
    val stack = IntArray(width * height)
    val components = ArrayList<BrightComponent>()

    for (start in 0 until width * height) {
        if (visited[start] || !mask[start]) continue
        components += floodFill(frame, mask, start, visited, stack)
    }
    return components.sortedByDescending { it.pixelCount }
}

private fun floodFill(
    frame: LumaFrame,
    mask: BooleanArray,
    start: Int,
    visited: BooleanArray,
    stack: IntArray,
): BrightComponent {
    val width = frame.width
    val height = frame.height
    val component = BrightComponent(height)
    var top = 0
    stack[top++] = start
    visited[start] = true

    while (top > 0) {
        val index = stack[--top]
        val x = index % width
        val y = index / width
        component.add(x, y, frame.luma[index].toInt() and 0xFF)

        if (x > 0) top = push(mask, index - 1, visited, stack, top)
        if (x < width - 1) top = push(mask, index + 1, visited, stack, top)
        if (y > 0) top = push(mask, index - width, visited, stack, top)
        if (y < height - 1) top = push(mask, index + width, visited, stack, top)
    }
    return component
}

private fun push(
    mask: BooleanArray,
    index: Int,
    visited: BooleanArray,
    stack: IntArray,
    top: Int,
): Int {
    if (visited[index] || !mask[index]) return top
    visited[index] = true
    stack[top] = index
    return top + 1
}
