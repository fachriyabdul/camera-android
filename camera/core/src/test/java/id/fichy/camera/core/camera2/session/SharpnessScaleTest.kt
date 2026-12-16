package id.fichy.camera.core.camera2.session

import org.junit.Assert.assertEquals
import org.junit.Test

class SharpnessScaleTest {

    @Test
    fun streamsNearTheCalibratedSizeAreMeasuredAsTheyAre() {
        assertEquals(1, sharpnessScaleFactor(640))
        assertEquals(1, sharpnessScaleFactor(1280))
        assertEquals(1, sharpnessScaleFactor(1600))
    }

    @Test
    fun largerStreamsAreShrunkToTheNearestSizeAroundTheCalibratedOne() {
        assertEquals(2, sharpnessScaleFactor(1920))
        assertEquals(2, sharpnessScaleFactor(2400))
        assertEquals(3, sharpnessScaleFactor(3200))
        assertEquals(3, sharpnessScaleFactor(4000))
    }
}
