package id.fichy.camera.core.detection

import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class LumaDownscalerTest {
    private val source = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)

    private fun upright(
        rotation: Int,
        target: Int = 100,
        bytes: ByteArray = source,
        rowStride: Int = 4,
        pixelStride: Int = 1,
    ) = LumaDownscaler.uprightLuma(
        plane = ByteBuffer.wrap(bytes),
        rowStride = rowStride,
        pixelStride = pixelStride,
        width = 4,
        height = 2,
        rotationDegrees = rotation,
        targetLongEdge = target,
        timestampMillis = 5L,
    )

    @Test
    fun keepsOrientationWithoutRotation() {
        val frame = upright(0)

        assertEquals(4, frame.width)
        assertEquals(2, frame.height)
        assertArrayEquals(source, frame.luma)
    }

    @Test
    fun rotatesClockwiseBy90() {
        val frame = upright(90)

        assertEquals(2, frame.width)
        assertEquals(4, frame.height)
        assertArrayEquals(byteArrayOf(5, 1, 6, 2, 7, 3, 8, 4), frame.luma)
    }

    @Test
    fun rotatesBy180() {
        val frame = upright(180)

        assertArrayEquals(byteArrayOf(8, 7, 6, 5, 4, 3, 2, 1), frame.luma)
    }

    @Test
    fun rotatesClockwiseBy270() {
        val frame = upright(270)

        assertEquals(2, frame.width)
        assertEquals(4, frame.height)
        assertArrayEquals(byteArrayOf(4, 8, 3, 7, 2, 6, 1, 5), frame.luma)
    }

    @Test
    fun normalizesNegativeAndLargeRotations() {
        assertArrayEquals(upright(270).luma, upright(-90).luma)
        assertArrayEquals(upright(90).luma, upright(450).luma)
    }

    @Test
    fun downscalesToTheTargetLongEdge() {
        val frame = upright(0, target = 2)

        assertEquals(2, frame.width)
        assertEquals(1, frame.height)
        assertArrayEquals(byteArrayOf(6, 8), frame.luma)
    }

    @Test
    fun skipsRowPaddingAndPixelInterleaving() {
        val padded = byteArrayOf(1, 0, 2, 0, 3, 0, 4, 0, 9, 9, 5, 0, 6, 0, 7, 0, 8, 0, 9, 9)

        val frame = upright(0, bytes = padded, rowStride = 10, pixelStride = 2)

        assertArrayEquals(source, frame.luma)
    }

    @Test
    fun carriesTimestampAndUprightAspect() {
        val frame = upright(90)

        assertEquals(5L, frame.timestampMillis)
        assertEquals(0.5f, frame.previewAspect, 0.001f)
    }

    @Test
    fun copiesThePlaneSkippingPaddingAndInterleaving() {
        val padded = byteArrayOf(1, 0, 2, 0, 3, 0, 4, 0, 9, 9, 5, 0, 6, 0, 7, 0, 8, 0, 9, 9)
        val target = ByteArray(8)

        LumaDownscaler.copyLumaPlane(ByteBuffer.wrap(padded), rowStride = 10, pixelStride = 2, width = 4, height = 2, into = target)

        assertArrayEquals(source, target)
    }

    @Test
    fun copiesTightRowsWithoutReadingPastTheLastRow() {
        val padded = byteArrayOf(1, 2, 3, 4, 0, 0, 5, 6, 7, 8)
        val target = ByteArray(8)

        LumaDownscaler.copyLumaPlane(ByteBuffer.wrap(padded), rowStride = 6, pixelStride = 1, width = 4, height = 2, into = target)

        assertArrayEquals(source, target)
    }

    @Test
    fun boxDownscaleAveragesEachBlock() {
        val bytes = byteArrayOf(
            10, 20, 30, 40,
            30, 40, 50, 60,
            0, 0, 100, 100,
            0, 0, 100, 100,
        )
        val out = ByteArray(4)

        LumaDownscaler.boxDownscale(bytes, 4, 4, 2, out)

        assertArrayEquals(byteArrayOf(25, 45, 0, 100), out)
    }

    @Test
    fun boxDownscaleIgnoresTheRemainderOfOddSizes() {
        val bytes = ByteArray(5 * 3) { (it % 5 * 10).toByte() }
        val out = ByteArray(2)

        LumaDownscaler.boxDownscale(bytes, 5, 3, 2, out)

        assertArrayEquals(byteArrayOf(5, 25), out)
    }

    @Test
    fun boxDownscaleKeepsHighValuesUnsigned() {
        val bytes = byteArrayOf(-1, -1, -1, -1)
        val out = ByteArray(1)

        LumaDownscaler.boxDownscale(bytes, 2, 2, 2, out)

        assertEquals(255, out[0].toInt() and 0xFF)
    }

    @Test
    fun boxDownscaleAveragesLargerFactors() {
        val bytes = ByteArray(36) { (it % 6 * 10 + it / 6).toByte() }
        val out = ByteArray(4)

        LumaDownscaler.boxDownscale(bytes, 6, 6, 3, out)

        assertArrayEquals(byteArrayOf(11, 41, 14, 44), out)
    }
}
