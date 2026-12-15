package id.fichy.camera.core.sizing

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraAnalysisSizeTest {
    private val choices = listOf(
        CameraSizeCandidate(1920, 1080),
        CameraSizeCandidate(1280, 720),
        CameraSizeCandidate(640, 360),
        CameraSizeCandidate(1280, 960),
        CameraSizeCandidate(640, 480),
        CameraSizeCandidate(320, 240),
    )

    @Test
    fun picksLargestAffordableSizeWithMatchingWideAspect() {
        val selected = AnalysisSizeSelector.selectCandidate(choices, 16f / 9f)

        assertEquals(CameraSizeCandidate(640, 360), selected)
    }

    @Test
    fun picksLargestAffordableSizeWithMatchingStandardAspect() {
        val selected = AnalysisSizeSelector.selectCandidate(choices, 4f / 3f)

        assertEquals(CameraSizeCandidate(640, 480), selected)
    }

    @Test
    fun fallsBackToClosestAspectWhenNothingMatches() {
        val selected = AnalysisSizeSelector.selectCandidate(choices, 2f)

        assertEquals(CameraSizeCandidate(640, 360), selected)
    }

    @Test
    fun largerTargetPicksASourceWithEnoughResolution() {
        val selected = AnalysisSizeSelector.selectCandidate(choices, 16f / 9f, targetLongEdge = 1200)

        assertEquals(CameraSizeCandidate(1280, 720), selected)
    }

    @Test
    fun targetBeyondEveryChoiceFallsBackToTheLargest() {
        val selected = AnalysisSizeSelector.selectCandidate(choices, 16f / 9f, targetLongEdge = 4000)

        assertEquals(CameraSizeCandidate(1920, 1080), selected)
    }

    @Test
    fun usesSmallestMatchingSizeWhenAllAreTooLarge() {
        val large = listOf(CameraSizeCandidate(1920, 1080), CameraSizeCandidate(1280, 720))

        val selected = AnalysisSizeSelector.selectCandidate(large, 16f / 9f)

        assertEquals(CameraSizeCandidate(1280, 720), selected)
    }
}
