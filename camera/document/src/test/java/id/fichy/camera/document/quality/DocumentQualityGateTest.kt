package id.fichy.camera.document.quality

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.analysis.SharpnessMap
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.QuadStabilityTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentQualityGateTest {
    private val gate = DocumentQualityGate()

    private fun quad(left: Float = 0.1f, top: Float = 0.1f, right: Float = 0.9f, bottom: Float = 0.9f) = NormalizedQuad(
        topLeft = NormalizedPoint(left, top),
        topRight = NormalizedPoint(right, top),
        bottomRight = NormalizedPoint(right, bottom),
        bottomLeft = NormalizedPoint(left, bottom),
    )

    private fun uniform(value: Float) = SharpnessMap(4, 4, FloatArray(16) { value })

    private fun frame(millis: Long, sharpness: SharpnessMap? = uniform(1f), luma: Int = 128) = LumaFrame(
        width = 24,
        height = 32,
        luma = ByteArray(24 * 32) { luma.toByte() },
        timestampMillis = millis,
        previewAspect = 0.75f,
        sharpness = sharpness,
    )

    @Test
    fun twoGoodFramesAreReady() {
        assertEquals(QualityGateState.Waiting(null), gate.update(frame(0), quad()))
        assertEquals(QualityGateState.Ready, gate.update(frame(100), quad()))
    }

    @Test
    fun movingQuadWaits() {
        gate.update(frame(0), quad())

        val state = gate.update(frame(100), quad(left = 0.13f, right = 0.93f))

        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.Moving), state)
    }

    @Test
    fun blurryDocumentWaits() {
        val state = gate.update(frame(0, uniform(0.01f)), quad())

        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.Blurry), state)
    }

    @Test
    fun sharpTableOutsideTheQuadDoesNotHelp() {
        val values = FloatArray(16) { if (it % 4 < 2) 0.01f else 5f }

        val state = gate.update(frame(0, SharpnessMap(4, 4, values)), quad(left = 0.05f, right = 0.5f))

        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.Blurry), state)
    }

    @Test
    fun documentWithoutTextureIsNotBlurry() {
        val blank = SharpnessMap(4, 4, FloatArray(16) { Float.NaN })

        gate.update(frame(0, blank), quad())

        assertEquals(QualityGateState.Ready, gate.update(frame(100, blank), quad()))
        assertNull(gate.lastSharpness)
    }

    @Test
    fun missingSharpnessMapIsNotBlurry() {
        gate.update(frame(0, null), quad())

        assertEquals(QualityGateState.Ready, gate.update(frame(100, null), quad()))
    }

    @Test
    fun darkAndClippedFramesWait() {
        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.TooDark), gate.update(frame(0, luma = 20), quad()))
        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.TooBright), gate.update(frame(100, luma = 255), quad()))
    }

    @Test
    fun sharpnessDipWaits() {
        gate.update(frame(0, uniform(1f)), quad())

        val state = gate.update(frame(100, uniform(0.5f)), quad())

        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.Blurry), state)
        assertEquals(0.5f, gate.lastSharpness!!, 0.001f)
    }

    @Test
    fun badFrameRestartsTheCount() {
        gate.update(frame(0), quad())
        gate.update(frame(100, luma = 20), quad())

        assertEquals(QualityGateState.Waiting(null), gate.update(frame(200), quad()))
        assertEquals(QualityGateState.Ready, gate.update(frame(300), quad()))
    }

    @Test
    fun timesOutAfterTwoSeconds() {
        gate.update(frame(1_000, luma = 20), quad())

        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.TooDark), gate.update(frame(2_999, luma = 20), quad()))
        assertEquals(QualityGateState.TimedOut, gate.update(frame(3_000, luma = 20), quad()))
    }

    @Test
    fun sameTimestampDoesNotCountAsMovement() {
        gate.update(frame(500), quad())

        assertEquals(QualityGateState.Ready, gate.update(frame(500), quad(left = 0.3f, right = 0.95f)))
    }

    @Test
    fun resetForgetsEverything() {
        gate.update(frame(0, uniform(1f)), quad())
        gate.update(frame(5_000, luma = 20), quad())
        gate.reset()

        val state = gate.update(frame(9_000, uniform(0.5f), luma = 20), quad())

        assertEquals(QualityGateState.Waiting(DocumentQualityIssue.TooDark), state)
        assertNotNull(gate.lastSharpness)
        assertEquals(QualityGateState.Waiting(null), gate.update(frame(9_100, uniform(0.5f)), quad()))
    }

    @Test
    fun aMissedDetectionInsideTheGraceKeepsTheClock() {
        val tracker = QuadStabilityTracker(stableMillis = 100, lostGraceMillis = 400)
        var final: QualityGateState? = null
        var millis = 0L
        while (millis <= 2_600L) {
            val detected = if ((millis / 200L) % 2L == 0L) quad() else null
            val state = gate.update(frame(millis, luma = 10), tracker.update(detected, millis))
            if (state != null) final = state
            millis += 200L
        }

        assertEquals(QualityGateState.TimedOut, final)
    }

    @Test
    fun searchingClearsTheGate() {
        gate.update(frame(0, luma = 10), DocumentLock.Locked(quad()))

        assertNull(gate.update(frame(1_000, luma = 10), DocumentLock.Searching))
        assertEquals(
            QualityGateState.Waiting(DocumentQualityIssue.TooDark),
            gate.update(frame(2_500, luma = 10), DocumentLock.Locked(quad())),
        )
    }

    @Test
    fun trackingBeforeTheLockClearsTheGate() {
        gate.update(frame(0, luma = 10), DocumentLock.Locked(quad()))

        assertNull(gate.update(frame(1_000, luma = 10), DocumentLock.Tracking(quad(), 0.5f)))
        assertEquals(
            QualityGateState.Waiting(DocumentQualityIssue.TooDark),
            gate.update(frame(2_500, luma = 10), DocumentLock.Locked(quad())),
        )
    }
}
