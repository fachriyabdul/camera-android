package id.fichy.camera.core.camera2.session

import java.nio.ByteBuffer

internal fun yuv420ToNv21(
    y: ByteBuffer,
    yRowStride: Int,
    yPixelStride: Int,
    u: ByteBuffer,
    v: ByteBuffer,
    chromaRowStride: Int,
    chromaPixelStride: Int,
    width: Int,
    height: Int,
    into: ByteArray,
) {
    require(width % 2 == 0 && height % 2 == 0) { "width and height must be even" }
    val lumaSize = width * height
    require(into.size >= lumaSize * 3 / 2) { "output is too small" }
    val lumaRows = y.duplicate()
    for (row in 0 until height) {
        val rowStart = row * yRowStride
        if (yPixelStride == 1) {
            lumaRows.position(rowStart)
            lumaRows.get(into, row * width, width)
        } else {
            for (column in 0 until width) into[row * width + column] = y.get(rowStart + column * yPixelStride)
        }
    }
    val chromaColumns = width / 2
    val span = (chromaColumns - 1) * chromaPixelStride + 1
    val rowU = ByteArray(span)
    val rowV = ByteArray(span)
    val uRows = u.duplicate()
    val vRows = v.duplicate()
    var offset = lumaSize
    for (row in 0 until height / 2) {
        val rowStart = row * chromaRowStride
        uRows.position(rowStart)
        uRows.get(rowU, 0, span)
        vRows.position(rowStart)
        vRows.get(rowV, 0, span)
        var index = 0
        for (column in 0 until chromaColumns) {
            into[offset++] = rowV[index]
            into[offset++] = rowU[index]
            index += chromaPixelStride
        }
    }
}
