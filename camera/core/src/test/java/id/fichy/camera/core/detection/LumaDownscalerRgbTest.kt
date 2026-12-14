package id.fichy.camera.core.detection

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LumaDownscalerRgbTest {

    private fun buffer(vararg values: Int) = ByteBuffer.wrap(ByteArray(values.size) { values[it].toByte() })

    private fun frame(y: ByteBuffer, u: ByteBuffer?, v: ByteBuffer?, rotation: Int = 0) =
        LumaDownscaler.upright(
            plane = y,
            rowStride = 4,
            pixelStride = 1,
            chromaU = u,
            chromaV = v,
            chromaRowStride = 2,
            chromaPixelStride = 1,
            width = 4,
            height = 4,
            rotationDegrees = rotation,
            targetLongEdge = 100,
            timestampMillis = 0L,
        )

    private val ramp = buffer(10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120, 130, 140, 150, 160)

    @Test
    fun lumaOnlyFrameHasNoColor() {
        assertNull(frame(ramp, null, null).argb)
    }

    @Test
    fun neutralChromaGivesGrayEqualToLuma() {
        val neutral = buffer(128, 128, 128, 128)
        val result = frame(ramp, neutral, neutral)
        val argb = assertNotNull(result.argb).let { result.argb!! }
        for (i in argb.indices) {
            assertEquals(0xFF, argb[i] ushr 24)
            assertEquals(result.luma[i].toInt() and 0xFF, argb[i] and 0xFF)
            assertEquals(result.luma[i].toInt() and 0xFF, (argb[i] shr 8) and 0xFF)
            assertEquals(result.luma[i].toInt() and 0xFF, (argb[i] shr 16) and 0xFF)
        }
    }

    @Test
    fun strongRedChromaRaisesRedAndLowersGreen() {
        val gray = buffer(128, 128, 128, 128)
        val red = buffer(255, 255, 255, 255)
        val argb = frame(buffer(*IntArray(16) { 128 }), gray, red).argb!!
        val pixel = argb[0]
        assertEquals(255, (pixel shr 16) and 0xFF)
        assertEquals(128, pixel and 0xFF)
        assertEquals(38, (pixel shr 8) and 0xFF)
    }

    @Test
    fun rotationKeepsColorAndLumaAligned() {
        val neutral = buffer(128, 128, 128, 128)
        val result = frame(ramp, neutral, neutral, rotation = 90)
        val argb = result.argb!!
        for (i in argb.indices) {
            assertEquals(result.luma[i].toInt() and 0xFF, argb[i] and 0xFF)
        }
    }
}
