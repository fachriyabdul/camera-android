package id.fichy.camera.core.focus

import id.fichy.camera.core.preview.PreviewTransformSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FocusPointMapperTest {
    private val base = PreviewTransformSnapshot(
        viewWidth = 1000,
        viewHeight = 2000,
        bufferWidth = 1000f,
        bufferHeight = 2000f,
        scale = 1f,
        dx = 0f,
        dy = 0f,
        rotationDegrees = 0f,
    )

    private fun assertPoint(expectedX: Float, expectedY: Float, actual: SensorPoint?) {
        assertNotNull(actual)
        assertEquals(expectedX, actual!!.x, 0.0001f)
        assertEquals(expectedY, actual.y, 0.0001f)
    }

    @Test
    fun backSensor90MapsQuadrant() {
        assertPoint(0.75f, 0.75f, FocusPointMapper.toSensorPoint(0.25f, 0.75f, base, 90, false, 1f))
    }

    @Test
    fun centerMapsToCenterForAllRotations() {
        for (degrees in listOf(0, 90, 180, 270)) {
            for (mirrored in listOf(false, true)) {
                assertPoint(0.5f, 0.5f, FocusPointMapper.toSensorPoint(0.5f, 0.5f, base, degrees, mirrored, 1f))
            }
        }
    }

    @Test
    fun rotation180() {
        assertPoint(0.75f, 0.25f, FocusPointMapper.toSensorPoint(0.25f, 0.75f, base, 180, false, 1f))
    }

    @Test
    fun rotation270() {
        assertPoint(0.25f, 0.25f, FocusPointMapper.toSensorPoint(0.25f, 0.75f, base, 270, false, 1f))
    }

    @Test
    fun rotation0IsIdentity() {
        assertPoint(0.25f, 0.75f, FocusPointMapper.toSensorPoint(0.25f, 0.75f, base, 0, false, 1f))
    }

    @Test
    fun mirroredFrontSensor270() {
        assertPoint(0.4f, 0.9f, FocusPointMapper.toSensorPoint(0.1f, 0.6f, base, 270, true, 1f))
    }

    @Test
    fun zoomTwoPullsTowardCenter() {
        assertPoint(0.5f, 0.375f, FocusPointMapper.toSensorPoint(0.75f, 0.5f, base, 90, false, 2f))
    }

    @Test
    fun zoomRatioIsOnlyAppliedBeforeApi30() {
        assertEquals(3f, FocusPointMapper.effectiveZoom(29, 3f), 0f)
        assertEquals(1f, FocusPointMapper.effectiveZoom(30, 3f), 0f)
    }

    @Test
    fun widerStreamShrinksTheShortAxis() {
        assertPoint(
            0.5f,
            0.125f,
            FocusPointMapper.toSensorPoint(0.5f, 0f, base, 0, false, 1f, activeAspect = 4f / 3f, streamAspect = 16f / 9f),
        )
    }

    @Test
    fun narrowerStreamShrinksTheOtherAxis() {
        assertPoint(
            0.125f,
            0.5f,
            FocusPointMapper.toSensorPoint(0f, 0.5f, base, 0, false, 1f, activeAspect = 4f / 3f, streamAspect = 1f),
        )
    }

    @Test
    fun fitLetterboxReturnsNull() {
        val fit = base.copy(bufferHeight = 1000f, dy = 500f)

        assertNull(FocusPointMapper.toSensorPoint(0.5f, 0.05f, fit, 0, false, 1f))
        assertPoint(0.5f, 0.5f, FocusPointMapper.toSensorPoint(0.5f, 0.5f, fit, 0, false, 1f))
    }

    @Test
    fun invalidInputsReturnNull() {
        val invalid = listOf(Float.NaN, Float.POSITIVE_INFINITY, -0.1f, 1.1f)
        for (value in invalid) {
            assertNull(FocusPointMapper.toSensorPoint(value, 0.5f, base, 0, false, 1f))
            assertNull(FocusPointMapper.toSensorPoint(0.5f, value, base, 0, false, 1f))
        }
        assertNull(FocusPointMapper.toSensorPoint(0.5f, 0.5f, null, 0, false, 1f))
    }

    @Test
    fun regionAroundCenter() {
        assertEquals(
            FocusRegion(1775, 1275, 450, 450),
            FocusPointMapper.regionAround(SensorPoint(0.5f, 0.5f), 0, 0, 4000, 3000),
        )
    }

    @Test
    fun regionIsClampedInsideActiveArray() {
        assertEquals(
            FocusRegion(0, 0, 450, 450),
            FocusPointMapper.regionAround(SensorPoint(0f, 0f), 0, 0, 4000, 3000),
        )
        assertEquals(
            FocusRegion(3550, 2550, 450, 450),
            FocusPointMapper.regionAround(SensorPoint(1f, 1f), 0, 0, 4000, 3000),
        )
    }

    @Test
    fun regionRespectsActiveArrayOffset() {
        assertEquals(
            FocusRegion(100 + 1775, 50 + 1275, 450, 450),
            FocusPointMapper.regionAround(SensorPoint(0.5f, 0.5f), 100, 50, 4000, 3000),
        )
    }
}
