package id.fichy.camera.core.api.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FrameAnalysisConfigTest {

    @Test
    fun defaultsMatchWhatTheReceiptDetectorIsTunedFor() {
        val config = FrameAnalysisConfig()
        assertEquals(240, config.targetLongEdge)
        assertEquals(12, config.maxFps)
        assertEquals(AnalysisFormat.Luma, config.format)
    }

    @Test
    fun rejectsOutOfRangeValues() {
        assertThrows(IllegalArgumentException::class.java) { FrameAnalysisConfig(targetLongEdge = 8) }
        assertThrows(IllegalArgumentException::class.java) { FrameAnalysisConfig(targetLongEdge = 5000) }
        assertThrows(IllegalArgumentException::class.java) { FrameAnalysisConfig(maxFps = 0) }
        assertThrows(IllegalArgumentException::class.java) { FrameAnalysisConfig(maxFps = 61) }
    }
}
