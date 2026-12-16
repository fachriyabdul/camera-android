package id.fichy.camera.document.quality

import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.analysis.SharpnessMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuadSamplingTest {
    private val diamond = NormalizedQuad(
        topLeft = NormalizedPoint(0.5f, 0.1f),
        topRight = NormalizedPoint(0.9f, 0.5f),
        bottomRight = NormalizedPoint(0.5f, 0.9f),
        bottomLeft = NormalizedPoint(0.1f, 0.5f),
    )

    private val reversed = NormalizedQuad(
        topLeft = diamond.topLeft,
        topRight = diamond.bottomLeft,
        bottomRight = diamond.bottomRight,
        bottomLeft = diamond.topRight,
    )

    @Test
    fun containsPointsInsideAndRejectsOutside() {
        assertTrue(diamond.contains(0.5f, 0.5f))
        assertTrue(diamond.contains(0.7f, 0.5f))
        assertFalse(diamond.contains(0.15f, 0.15f))
        assertFalse(diamond.contains(0.95f, 0.5f))
    }

    @Test
    fun containsDoesNotDependOnTheWindingOrder() {
        assertTrue(reversed.contains(0.5f, 0.5f))
        assertFalse(reversed.contains(0.15f, 0.15f))
    }

    @Test
    fun medianInsideUsesOnlyTilesWhoseCentreIsInsideAndSkipsGaps() {
        val values = floatArrayOf(
            9f, 1f, 3f, 9f,
            9f, 2f, Float.NaN, 9f,
            9f, 9f, 9f, 9f,
            9f, 9f, 9f, 9f,
        )
        val upperMiddle = NormalizedQuad(
            topLeft = NormalizedPoint(0.3f, 0.05f),
            topRight = NormalizedPoint(0.7f, 0.05f),
            bottomRight = NormalizedPoint(0.7f, 0.45f),
            bottomLeft = NormalizedPoint(0.3f, 0.45f),
        )

        assertEquals(2f, SharpnessMap(4, 4, values).medianInside(upperMiddle)!!, 0f)
    }

    @Test
    fun medianInsideIsNullWithoutTexturedTiles() {
        val blank = SharpnessMap(4, 4, FloatArray(16) { Float.NaN })

        assertNull(blank.medianInside(diamond))
    }
}
