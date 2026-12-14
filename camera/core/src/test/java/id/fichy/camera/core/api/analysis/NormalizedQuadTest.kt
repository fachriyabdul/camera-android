package id.fichy.camera.core.api.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NormalizedQuadTest {
    private val square = NormalizedQuad(
        topLeft = NormalizedPoint(0f, 0f),
        topRight = NormalizedPoint(1f, 0f),
        bottomRight = NormalizedPoint(1f, 1f),
        bottomLeft = NormalizedPoint(0f, 1f),
    )

    @Test
    fun areaOfUnitSquareIsOne() {
        assertEquals(1f, square.area, 0.0001f)
    }

    @Test
    fun squareIsConvex() {
        assertTrue(square.isConvex)
    }

    @Test
    fun bowTieIsNotConvex() {
        val bowTie = square.copy(topRight = square.bottomRight, bottomRight = square.topRight)

        assertFalse(bowTie.isConvex)
    }

    @Test
    fun maxCornerDistanceUsesTheFarthestCorner() {
        val moved = square.copy(bottomRight = NormalizedPoint(1f, 1.3f))

        assertEquals(0.3f, square.maxCornerDistanceTo(moved), 0.0001f)
    }

    @Test
    fun blendMovesEachCornerTowardTheTarget() {
        val shifted = NormalizedQuad(
            topLeft = NormalizedPoint(0.2f, 0.4f),
            topRight = NormalizedPoint(1.2f, 0.4f),
            bottomRight = NormalizedPoint(1.2f, 1.4f),
            bottomLeft = NormalizedPoint(0.2f, 1.4f),
        )

        val blended = square.blendToward(shifted, 0.5f)

        assertEquals(NormalizedPoint(0.1f, 0.2f), blended.topLeft)
        assertEquals(NormalizedPoint(1.1f, 0.2f), blended.topRight)
        assertEquals(NormalizedPoint(1.1f, 1.2f), blended.bottomRight)
        assertEquals(NormalizedPoint(0.1f, 1.2f), blended.bottomLeft)
    }

    @Test
    fun longSideIsTheLongestEdge() {
        val tall = NormalizedQuad(
            topLeft = NormalizedPoint(0f, 0f),
            topRight = NormalizedPoint(0.5f, 0f),
            bottomRight = NormalizedPoint(0.5f, 2f),
            bottomLeft = NormalizedPoint(0f, 2f),
        )

        assertEquals(2f, tall.longSide, 0.0001f)
    }
}
