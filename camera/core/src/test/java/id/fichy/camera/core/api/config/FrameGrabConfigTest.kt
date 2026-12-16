package id.fichy.camera.core.api.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameGrabConfigTest {

    @Test
    fun defaultsAskForA1920PixelStreamAndFiveBufferedFramesWithoutLockingTheFrameRate() {
        val config = FrameGrabConfig()
        assertEquals(1920, config.longEdge)
        assertEquals(5, config.bufferFrames)
        assertFalse(config.limitMotionBlur)
        assertTrue(FrameGrabConfig(limitMotionBlur = true).limitMotionBlur)
    }

    @Test
    fun rejectsOutOfRangeValues() {
        assertThrows(IllegalArgumentException::class.java) { FrameGrabConfig(longEdge = 639) }
        assertThrows(IllegalArgumentException::class.java) { FrameGrabConfig(longEdge = 4097) }
        assertThrows(IllegalArgumentException::class.java) { FrameGrabConfig(bufferFrames = 0) }
        assertThrows(IllegalArgumentException::class.java) { FrameGrabConfig(bufferFrames = 11) }
    }

    @Test
    fun analysisHasNoFrameGrabByDefault() {
        assertNull(FrameAnalysisConfig().frameGrab)
    }

    @Test
    fun frameGrabRaisesTheCameraStreamToItsLongEdge() {
        assertEquals(1920, FrameAnalysisConfig(frameGrab = FrameGrabConfig(longEdge = 1920)).cameraLongEdge)
        assertEquals(
            2560,
            FrameAnalysisConfig(sharpness = true, frameGrab = FrameGrabConfig(longEdge = 2560)).cameraLongEdge,
        )
        assertEquals(
            1920,
            FrameAnalysisConfig(targetLongEdge = 1920, frameGrab = FrameGrabConfig(longEdge = 640)).cameraLongEdge,
        )
    }
}
