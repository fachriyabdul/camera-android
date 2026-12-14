package id.fichy.camera.core.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoVisibleRegionTest {

    @Test
    fun tallViewCutsTheSidesOfAnUprightFrame() {
        val region = VideoVisibleRegion.compute(1920, 1080, 90, viewAspect = 9f / 20f, targetAspect = null)!!
        assertEquals(0.1f, region.left, 1e-3f)
        assertEquals(0.9f, region.right, 1e-3f)
        assertEquals(0f, region.top, 1e-4f)
        assertEquals(1f, region.bottom, 1e-4f)
    }

    @Test
    fun wideFrameInATallViewCutsTheSides() {
        val region = VideoVisibleRegion.compute(1440, 1080, 0, viewAspect = 9f / 16f, targetAspect = null)!!
        assertEquals(0.2891f, region.left, 1e-3f)
        assertEquals(0.7109f, region.right, 1e-3f)
        assertEquals(0f, region.top, 1e-4f)
        assertEquals(1f, region.bottom, 1e-4f)
    }

    @Test
    fun matchingAspectNeedsNoCrop() {
        assertNull(VideoVisibleRegion.compute(1920, 1080, 0, viewAspect = 16f / 9f, targetAspect = null))
        assertNull(VideoVisibleRegion.compute(1920, 1080, 90, viewAspect = 9f / 16f, targetAspect = null))
    }

    @Test
    fun targetAloneCropsTheWholeFrame() {
        val region = VideoVisibleRegion.compute(1920, 1080, 90, viewAspect = null, targetAspect = 0.75f)!!
        assertEquals(0f, region.left, 1e-4f)
        assertEquals(1f, region.right, 1e-4f)
        assertEquals(0.125f, region.top, 1e-3f)
        assertEquals(0.875f, region.bottom, 1e-3f)
    }

    @Test
    fun targetIsCroppedInsideTheVisibleArea() {
        val region = VideoVisibleRegion.compute(1920, 1080, 90, viewAspect = 0.45f, targetAspect = 0.75f)!!
        assertEquals(0.1f, region.left, 1e-3f)
        assertEquals(0.9f, region.right, 1e-3f)
        assertEquals(0.2f, region.top, 1e-3f)
        assertEquals(0.8f, region.bottom, 1e-3f)
    }

    @Test
    fun noViewAndNoTargetMeansNoCrop() {
        assertNull(VideoVisibleRegion.compute(1920, 1080, 0, viewAspect = null, targetAspect = null))
    }

    @Test
    fun invalidInputGivesNull() {
        assertNull(VideoVisibleRegion.compute(0, 1080, 0, viewAspect = 1f, targetAspect = null))
        assertNull(VideoVisibleRegion.compute(1920, 1080, 0, viewAspect = 0f, targetAspect = null))
        assertNull(VideoVisibleRegion.compute(1920, 1080, 0, viewAspect = null, targetAspect = -1f))
    }
}
