package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentQuadDetectorTest {
    private val detector = DocumentQuadDetector()

    private fun frame(
        width: Int,
        height: Int,
        background: Int,
        isBright: (x: Int, y: Int) -> Boolean,
        bright: Int = 210,
    ): LumaFrame {
        val data = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                data[y * width + x] = (if (isBright(x, y)) bright else background).toByte()
            }
        }
        return LumaFrame(width, height, data, timestampMillis = 0L, previewAspect = width.toFloat() / height)
    }

    private fun rectangle(left: Int, top: Int, right: Int, bottom: Int): (Int, Int) -> Boolean =
        { x, y -> x in left until right && y in top until bottom }

    private fun assertNear(expected: NormalizedPoint, actual: NormalizedPoint, tolerance: Float = 0.05f) {
        assertEquals("x", expected.x, actual.x, tolerance)
        assertEquals("y", expected.y, actual.y, tolerance)
    }

    @Test
    fun detectsBrightReceiptOnDarkBackground() {
        val quad = detector.detect(frame(100, 140, 30, rectangle(20, 15, 80, 125)))

        assertNotNull(quad)
        assertNear(NormalizedPoint(0.2f, 15f / 140), quad!!.topLeft)
        assertNear(NormalizedPoint(0.8f, 15f / 140), quad.topRight)
        assertNear(NormalizedPoint(0.8f, 125f / 140), quad.bottomRight)
        assertNear(NormalizedPoint(0.2f, 125f / 140), quad.bottomLeft)
    }

    @Test
    fun detectsTiltedReceipt() {
        val angle = Math.toRadians(15.0)
        val centerX = 50.0
        val centerY = 70.0
        val halfWidth = 28.0
        val halfHeight = 50.0
        val inside = { x: Int, y: Int ->
            val dx = x + 0.5 - centerX
            val dy = y + 0.5 - centerY
            val localX = dx * cos(angle) + dy * sin(angle)
            val localY = -dx * sin(angle) + dy * cos(angle)
            abs(localX) <= halfWidth && abs(localY) <= halfHeight
        }

        val quad = detector.detect(frame(100, 140, 30, inside))

        assertNotNull(quad)
        fun expected(localX: Double, localY: Double) = NormalizedPoint(
            ((centerX + localX * cos(angle) - localY * sin(angle)) / 100).toFloat(),
            ((centerY + localX * sin(angle) + localY * cos(angle)) / 140).toFloat(),
        )
        assertNear(expected(-halfWidth, -halfHeight), quad!!.topLeft)
        assertNear(expected(halfWidth, -halfHeight), quad.topRight)
        assertNear(expected(halfWidth, halfHeight), quad.bottomRight)
        assertNear(expected(-halfWidth, halfHeight), quad.bottomLeft)
    }

    @Test
    fun ignoresUniformFrame() {
        assertNull(detector.detect(frame(100, 140, 30, isBright = { _, _ -> false })))
    }

    @Test
    fun ignoresReceiptThatIsTooSmall() {
        assertNull(detector.detect(frame(100, 140, 30, rectangle(38, 50, 62, 80))))
    }

    @Test
    fun acceptsReceiptClippedByOneSideOfTheFrame() {
        val quad = detector.detect(frame(100, 140, 30, rectangle(0, 15, 80, 125)))

        assertNotNull(quad)
        assertEquals("L", detector.lastTouchedSides)
    }

    @Test
    fun acceptsReceiptSpanningTheFullWidth() {
        val quad = detector.detect(frame(100, 140, 30, rectangle(0, 10, 100, 130)))

        assertNotNull(quad)
        assertEquals("LR", detector.lastTouchedSides)
    }

    @Test
    fun ignoresRegionTouchingThreeSidesOfTheFrame() {
        assertNull(detector.detect(frame(100, 140, 30, rectangle(0, 0, 100, 100))))
        assertEquals(DocumentRejection.TouchesBorder, detector.lastRejection)
    }

    @Test
    fun ignoresLowContrastScene() {
        assertNull(detector.detect(frame(100, 140, 120, rectangle(20, 15, 80, 125), bright = 140)))
    }

    @Test
    fun acceptsNearlySquareReceipt() {
        assertNotNull(detector.detect(frame(100, 140, 30, rectangle(20, 30, 80, 92))))
    }

    @Test
    fun ignoresNonRectangularBlob() {
        val triangle = { x: Int, y: Int -> y in 15 until 125 && x in 20 until (20 + (y - 15) * 60 / 110) }

        assertNull(detector.detect(frame(100, 140, 30, triangle)))
    }

    @Test
    fun picksTheLargerOfTwoBrightRegions() {
        val both = { x: Int, y: Int ->
            rectangle(10, 10, 40, 50)(x, y) || rectangle(30, 55, 80, 135)(x, y)
        }

        val quad = detector.detect(frame(100, 140, 30, both))

        assertNotNull(quad)
        assertEquals(0.3f, quad!!.topLeft.x, 0.05f)
        assertEquals(55f / 140, quad.topLeft.y, 0.05f)
    }

    @Test
    fun quadAreaMatchesTheDetectedRegion() {
        val quad: NormalizedQuad = detector.detect(frame(100, 140, 30, rectangle(20, 15, 80, 125)))!!

        assertEquals(6600f / 14000f, quad.area, 0.03f)
    }

    @Test
    fun picksReceiptOverBrightBackgroundLinkedByThinBridge() {
        val luma = { x: Int, y: Int ->
            when {
                x in 25 until 75 && y in 60 until 130 -> 220
                y in 0 until 50 -> 110
                x in 48 until 50 && y in 50 until 60 -> 110
                else -> 30
            }
        }
        val data = ByteArray(100 * 140) { luma(it % 100, it / 100).toByte() }

        val quad = detector.detect(LumaFrame(100, 140, data, timestampMillis = 0L, previewAspect = 100f / 140))

        assertNotNull(quad)
        assertNear(NormalizedPoint(0.25f, 60f / 140), quad!!.topLeft)
        assertNear(NormalizedPoint(0.75f, 130f / 140), quad.bottomRight)
    }

    @Test
    fun ignoresWedgeWhoseOppositeSidesDifferTooMuch() {
        val wedge = { x: Int, y: Int -> y in 15 until 125 && x in 20 until (25 + (y - 15) * 55 / 110) }

        assertNull(detector.detect(frame(100, 140, 30, wedge)))
        assertEquals(DocumentRejection.Skewed, detector.lastRejection)
    }
}
