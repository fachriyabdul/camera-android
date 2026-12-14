package id.fichy.core.camera.zoom

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraZoomCalculatorTest {

    @Test
    fun maxRatioFollowsHardwareBelowTheAppLimit() {
        assertEquals(3.5f, CameraZoomCalculator.maxRatio(3.5f), 0f)
    }

    @Test
    fun maxRatioIsCappedAtTheAppLimit() {
        assertEquals(CameraZoomCalculator.MAX_APP_RATIO, CameraZoomCalculator.maxRatio(10f), 0f)
    }

    @Test
    fun maxRatioIsOneWhenHardwareReportsNothingUsable() {
        assertEquals(1f, CameraZoomCalculator.maxRatio(null), 0f)
        assertEquals(1f, CameraZoomCalculator.maxRatio(0.5f), 0f)
        assertEquals(1f, CameraZoomCalculator.maxRatio(Float.NaN), 0f)
    }

    @Test
    fun clampKeepsRatioInsideTheRange() {
        assertEquals(1f, CameraZoomCalculator.clamp(0.4f, 4f), 0f)
        assertEquals(2.5f, CameraZoomCalculator.clamp(2.5f, 4f), 0f)
        assertEquals(4f, CameraZoomCalculator.clamp(9f, 4f), 0f)
    }

    @Test
    fun clampFallsBackToOneForInvalidInput() {
        assertEquals(1f, CameraZoomCalculator.clamp(Float.NaN, 4f), 0f)
        assertEquals(1f, CameraZoomCalculator.clamp(Float.POSITIVE_INFINITY, 4f), 0f)
    }

    @Test
    fun clampNeverExceedsOneWhenMaximumIsBelowOne() {
        assertEquals(1f, CameraZoomCalculator.clamp(3f, 0.5f), 0f)
    }

    @Test
    fun cropRegionAtOneXIsTheWholeActiveArray() {
        val region = CameraZoomCalculator.cropRegion(0, 0, 4000, 3000, 1f)

        assertEquals(ZoomCropRegion(0, 0, 4000, 3000), region)
    }

    @Test
    fun cropRegionIsCenteredAndShrinksByTheRatio() {
        val region = CameraZoomCalculator.cropRegion(0, 0, 4000, 3000, 2f)

        assertEquals(ZoomCropRegion(1000, 750, 3000, 2250), region)
    }

    @Test
    fun cropRegionRespectsAnActiveArrayThatDoesNotStartAtOrigin() {
        val region = CameraZoomCalculator.cropRegion(8, 4, 4000, 3000, 4f)

        assertEquals(ZoomCropRegion(1508, 1129, 2508, 1879), region)
    }

    @Test
    fun cropRegionClampsAnOutOfRangeRatio() {
        val tooLow = CameraZoomCalculator.cropRegion(0, 0, 4000, 3000, 0.2f)
        val tooHigh = CameraZoomCalculator.cropRegion(0, 0, 4000, 3000, 50f)

        assertEquals(ZoomCropRegion(0, 0, 4000, 3000), tooLow)
        assertEquals(ZoomCropRegion(1600, 1200, 2400, 1800), tooHigh)
    }
}
