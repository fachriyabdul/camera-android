package id.fichy.camera.core.detection

import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PerspectiveCropperTest {

    private fun rectangle(left: Float, top: Float, right: Float, bottom: Float) = NormalizedQuad(
        topLeft = NormalizedPoint(left, top),
        topRight = NormalizedPoint(right, top),
        bottomRight = NormalizedPoint(right, bottom),
        bottomLeft = NormalizedPoint(left, bottom),
    )

    @Test
    fun outputSizeFollowsTheQuadInPixels() {
        val size = PerspectiveCropper.outputSize(rectangle(0.1f, 0.1f, 0.9f, 0.9f), 1000, 2000)

        assertEquals(CropSize(800, 1600), size)
    }

    @Test
    fun outputSizeAveragesOppositeSides() {
        val trapezoid = NormalizedQuad(
            topLeft = NormalizedPoint(0.2f, 0.1f),
            topRight = NormalizedPoint(0.8f, 0.1f),
            bottomRight = NormalizedPoint(0.9f, 0.9f),
            bottomLeft = NormalizedPoint(0.1f, 0.9f),
        )

        val size = PerspectiveCropper.outputSize(trapezoid, 1000, 1000)!!

        assertEquals(700, size.width)
        assertEquals(806, size.height)
    }

    @Test
    fun outputSizeIsCappedToTheMaximumLongEdge() {
        val size = PerspectiveCropper.outputSize(rectangle(0f, 0f, 1f, 1f), 10_000, 20_000)

        assertEquals(CropSize(1200, 2400), size)
    }

    @Test
    fun outputSizeRejectsDegenerateQuads() {
        assertNull(PerspectiveCropper.outputSize(rectangle(0.5f, 0.5f, 0.5f, 0.5f), 1000, 1000))
        assertNull(PerspectiveCropper.outputSize(rectangle(0.1f, 0.1f, 0.9f, 0.1005f), 1000, 1000))
    }
}
