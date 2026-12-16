package id.fichy.camera.core.camera2.session

import id.fichy.camera.core.api.result.CameraError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewSessionShapesTest {

    @Test
    fun analysisIsKeptBeforeTheStillIsGivenUp() {
        assertEquals(
            listOf(
                PreviewSessionShape(analysis = true, still = true),
                PreviewSessionShape(analysis = true, still = false),
                PreviewSessionShape(analysis = false, still = false),
            ),
            previewSessionShapes(hasAnalysis = true, hasStill = true),
        )
    }

    @Test
    fun withoutAnalysisOnlyTheStillCanBeDropped() {
        assertEquals(
            listOf(
                PreviewSessionShape(analysis = false, still = true),
                PreviewSessionShape(analysis = false, still = false),
            ),
            previewSessionShapes(hasAnalysis = false, hasStill = true),
        )
    }

    @Test
    fun withoutAStillTheAnalysisIsTheOnlyOptionalOutput() {
        assertEquals(
            listOf(
                PreviewSessionShape(analysis = true, still = false),
                PreviewSessionShape(analysis = false, still = false),
            ),
            previewSessionShapes(hasAnalysis = true, hasStill = false),
        )
    }

    @Test
    fun aPlainPreviewHasASingleShape() {
        assertEquals(
            listOf(PreviewSessionShape(analysis = false, still = false)),
            previewSessionShapes(hasAnalysis = false, hasStill = false),
        )
    }

    @Test
    fun surfacesFollowThePreviewAnalysisStillOrder() {
        assertEquals(listOf("p", "a", "s"), Camera2SurfaceTargets.previewSessionOutputs("p", "a", "s"))
        assertEquals(listOf("p", "s"), Camera2SurfaceTargets.previewSessionOutputs("p", null, "s"))
        assertEquals(listOf("p"), Camera2SurfaceTargets.previewSessionOutputs("p"))
    }

    @Test
    fun onlyACaptureFailureDisablesTheInSessionStill() {
        assertTrue(failureDisablesInSessionStill(CameraError.CaptureFailed))
        assertFalse(failureDisablesInSessionStill(CameraError.FileWriteFailed))
        assertFalse(failureDisablesInSessionStill(CameraError.StorageUnavailable))
        assertFalse(failureDisablesInSessionStill(CameraError.InvalidConfig))
    }
}
