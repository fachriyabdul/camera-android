package id.fichy.camera.core.camera2.session

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.ByteBuffer

class YuvToNv21Test {
    private val width = 4
    private val height = 4

    private fun y(row: Int, column: Int) = (row * 10 + column)
    private fun u(row: Int, column: Int) = (100 + row * 2 + column)
    private fun v(row: Int, column: Int) = (200 + row * 2 + column)

    private fun expected(): ByteArray {
        val out = ByteArray(width * height * 3 / 2)
        for (r in 0 until height) for (c in 0 until width) out[r * width + c] = y(r, c).toByte()
        var i = width * height
        for (r in 0 until height / 2) for (c in 0 until width / 2) {
            out[i++] = v(r, c).toByte()
            out[i++] = u(r, c).toByte()
        }
        return out
    }

    private fun yPlane(rowStride: Int): ByteBuffer {
        val bytes = ByteArray(rowStride * height) { 99 }
        for (r in 0 until height) for (c in 0 until width) bytes[r * rowStride + c] = y(r, c).toByte()
        return ByteBuffer.wrap(bytes)
    }

    @Test
    fun separatePlanesAreInterleavedAsVU() {
        val uBytes = ByteArray(4) { u(it / 2, it % 2).toByte() }
        val vBytes = ByteArray(4) { v(it / 2, it % 2).toByte() }
        val out = ByteArray(width * height * 3 / 2)

        yuv420ToNv21(yPlane(width), width, 1, ByteBuffer.wrap(uBytes), ByteBuffer.wrap(vBytes), 2, 1, width, height, out)

        assertArrayEquals(expected(), out)
    }

    @Test
    fun interleavedPlanesWithPixelStrideTwoAreRead() {
        val memory = ByteArray(8)
        for (r in 0 until 2) for (c in 0 until 2) {
            memory[(r * 2 + c) * 2] = v(r, c).toByte()
            memory[(r * 2 + c) * 2 + 1] = u(r, c).toByte()
        }
        val vBuffer = ByteBuffer.wrap(memory.copyOfRange(0, 7))
        val uBuffer = ByteBuffer.wrap(memory.copyOfRange(1, 8))
        val out = ByteArray(width * height * 3 / 2)

        yuv420ToNv21(yPlane(width), width, 1, uBuffer, vBuffer, 4, 2, width, height, out)

        assertArrayEquals(expected(), out)
    }

    @Test
    fun rowPaddingInEveryPlaneIsSkipped() {
        val rowStride = width + 4
        val chromaStride = 6
        val uBytes = ByteArray(chromaStride * 2) { 55 }
        val vBytes = ByteArray(chromaStride * 2) { 66 }
        for (r in 0 until 2) for (c in 0 until 2) {
            uBytes[r * chromaStride + c] = u(r, c).toByte()
            vBytes[r * chromaStride + c] = v(r, c).toByte()
        }
        val out = ByteArray(width * height * 3 / 2)

        yuv420ToNv21(yPlane(rowStride), rowStride, 1, ByteBuffer.wrap(uBytes), ByteBuffer.wrap(vBytes), chromaStride, 1, width, height, out)

        assertArrayEquals(expected(), out)
    }

    @Test
    fun oddSizesAndSmallOutputsAreRejected() {
        val plane = ByteBuffer.wrap(ByteArray(64))
        assertThrows(IllegalArgumentException::class.java) {
            yuv420ToNv21(plane, 5, 1, plane, plane, 3, 1, 5, 4, ByteArray(30))
        }
        assertThrows(IllegalArgumentException::class.java) {
            yuv420ToNv21(plane, 4, 1, plane, plane, 2, 1, 4, 4, ByteArray(10))
        }
    }
}
