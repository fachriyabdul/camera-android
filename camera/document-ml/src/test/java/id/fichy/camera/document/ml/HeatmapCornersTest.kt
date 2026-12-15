package id.fichy.camera.document.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HeatmapCornersTest {
    private val size = 32

    private fun maps(vararg blobs: Triple<Int, Int, Float>): CornerHeatmaps {
        val values = FloatArray(4 * size * size)
        blobs.forEachIndexed { channel, (cx, cy, peak) ->
            for (dy in -2..2) for (dx in -2..2) {
                values[(channel * size + cy + dy) * size + cx + dx] = peak
            }
        }
        return CornerHeatmaps(4, size, size, values)
    }

    @Test
    fun decodesFourCornersAsNormalizedQuad() {
        val (quad, rejection) = decodeQuad(
            maps(Triple(6, 5, 0.9f), Triple(25, 5, 0.9f), Triple(25, 26, 0.9f), Triple(6, 26, 0.9f)),
            threshold = 0.3f,
            minPeak = 0.5f,
        )

        assertEquals(MlRejection.None, rejection)
        assertNotNull(quad)
        assertEquals((6 + 0.5f) / size, quad!!.topLeft.x, 0.02f)
        assertEquals((26 + 0.5f) / size, quad.bottomRight.y, 0.02f)
    }

    @Test
    fun rejectsWhenACornerIsMissing() {
        val values = FloatArray(4 * size * size)
        for (dy in -2..2) for (dx in -2..2) values[(5 + dy) * size + 6 + dx] = 0.9f
        val (quad, rejection) = decodeQuad(CornerHeatmaps(4, size, size, values), 0.3f, 0.5f)

        assertNull(quad)
        assertEquals(MlRejection.MissingCorner, rejection)
    }

    @Test
    fun rejectsWeakPeaks() {
        val (quad, rejection) = decodeQuad(
            maps(Triple(6, 5, 0.4f), Triple(25, 5, 0.4f), Triple(25, 26, 0.4f), Triple(6, 26, 0.4f)),
            threshold = 0.3f,
            minPeak = 0.5f,
        )

        assertNull(quad)
        assertEquals(MlRejection.WeakCorner, rejection)
    }

    @Test
    fun picksTheHeaviestBlobPerCorner() {
        val values = FloatArray(4 * size * size)
        fun blob(channel: Int, cx: Int, cy: Int, radius: Int, peak: Float) {
            for (dy in -radius..radius) for (dx in -radius..radius) values[(channel * size + cy + dy) * size + cx + dx] = peak
        }
        blob(0, 6, 5, 3, 0.9f)
        blob(0, 28, 28, 1, 0.9f)
        blob(1, 25, 5, 2, 0.9f)
        blob(2, 25, 26, 2, 0.9f)
        blob(3, 6, 26, 2, 0.9f)

        val (quad, _) = decodeQuad(CornerHeatmaps(4, size, size, values), 0.3f, 0.5f)

        assertEquals((6 + 0.5f) / size, quad!!.topLeft.x, 0.02f)
    }

    @Test
    fun completesTheFourthCornerWhenAHandCoversIt() {
        val full = maps(Triple(6, 5, 0.9f), Triple(25, 5, 0.9f), Triple(25, 26, 0.9f), Triple(6, 26, 0.9f))
        val values = full.values.copyOf()
        for (index in 3 * size * size until 4 * size * size) values[index] = 0f

        val (quad, rejection) = decodeQuad(CornerHeatmaps(4, size, size, values), 0.3f, 0.5f)

        assertEquals(MlRejection.None, rejection)
        assertEquals((6 + 0.5f) / size, quad!!.bottomLeft.x, 0.02f)
        assertEquals((26 + 0.5f) / size, quad.bottomLeft.y, 0.02f)
    }

    @Test
    fun completesAWeakCornerFromTheOtherThree() {
        val (quad, rejection) = decodeQuad(
            maps(Triple(6, 5, 0.9f), Triple(25, 5, 0.9f), Triple(25, 26, 0.9f), Triple(10, 20, 0.4f)),
            threshold = 0.3f,
            minPeak = 0.5f,
        )

        assertEquals(MlRejection.None, rejection)
        assertEquals((6 + 0.5f) / size, quad!!.bottomLeft.x, 0.02f)
    }

    @Test
    fun rejectsWhenTwoCornersAreHidden() {
        val full = maps(Triple(6, 5, 0.9f), Triple(25, 5, 0.9f), Triple(25, 26, 0.9f), Triple(6, 26, 0.9f))
        val values = full.values.copyOf()
        for (index in 2 * size * size until 4 * size * size) values[index] = 0f

        val (quad, rejection) = decodeQuad(CornerHeatmaps(4, size, size, values), 0.3f, 0.5f)

        assertNull(quad)
        assertEquals(MlRejection.MissingCorner, rejection)
    }
}
