package id.fichy.core.camera.detection

import id.fichy.core.camera.api.analysis.NormalizedPoint
import id.fichy.core.camera.api.analysis.NormalizedQuad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuadStabilityTrackerTest {
    private val tracker = QuadStabilityTracker(
        stableMillis = 700L,
        lostGraceMillis = 400L,
        stableCornerDistance = 0.04f,
        smoothingWeight = 0.5f,
    )

    private fun quad(offset: Float = 0f) = NormalizedQuad(
        topLeft = NormalizedPoint(0.2f + offset, 0.1f),
        topRight = NormalizedPoint(0.8f + offset, 0.1f),
        bottomRight = NormalizedPoint(0.8f + offset, 0.9f),
        bottomLeft = NormalizedPoint(0.2f + offset, 0.9f),
    )

    @Test
    fun startsSearching() {
        assertEquals(ReceiptLock.Searching, tracker.update(null, 0L))
    }

    @Test
    fun locksOnlyAfterTheStableDuration() {
        assertTrue(tracker.update(quad(), 0L) is ReceiptLock.Tracking)
        assertTrue(tracker.update(quad(), 300L) is ReceiptLock.Tracking)
        assertTrue(tracker.update(quad(), 699L) is ReceiptLock.Tracking)
        assertTrue(tracker.update(quad(), 700L) is ReceiptLock.Locked)
    }

    @Test
    fun progressGrowsWhileHolding() {
        tracker.update(quad(), 0L)

        val tracking = tracker.update(quad(), 350L) as ReceiptLock.Tracking

        assertEquals(0.5f, tracking.progress, 0.01f)
    }

    @Test
    fun pixelJitterDoesNotRestartTheClock() {
        var lock: ReceiptLock = ReceiptLock.Searching
        for (step in 0..8) {
            val jitter = if (step % 2 == 0) 0f else 0.03f
            lock = tracker.update(quad(jitter), step * 100L)
        }

        assertTrue(lock is ReceiptLock.Locked)
    }

    @Test
    fun slowDriftStillLocks() {
        var lock: ReceiptLock = ReceiptLock.Searching
        for (step in 0..8) {
            lock = tracker.update(quad(step * 0.01f), step * 100L)
        }

        assertTrue(lock is ReceiptLock.Locked)
    }

    @Test
    fun largeMovementRestartsTheClock() {
        tracker.update(quad(), 0L)
        tracker.update(quad(), 500L)
        tracker.update(quad(0.2f), 600L)

        var lock: ReceiptLock = ReceiptLock.Searching
        for (time in 700L..1_300L step 100L) {
            lock = tracker.update(quad(0.2f), time)
        }
        assertTrue(lock is ReceiptLock.Tracking)

        assertTrue(tracker.update(quad(0.2f), 1_400L) is ReceiptLock.Locked)
    }

    @Test
    fun briefLossKeepsTracking() {
        tracker.update(quad(), 0L)
        tracker.update(quad(), 400L)

        assertTrue(tracker.update(null, 700L) is ReceiptLock.Tracking)
        assertTrue(tracker.update(quad(), 800L) is ReceiptLock.Locked)
    }

    @Test
    fun longLossResetsToSearching() {
        tracker.update(quad(), 0L)
        tracker.update(quad(), 400L)

        assertEquals(ReceiptLock.Searching, tracker.update(null, 1_000L))

        val restarted = tracker.update(quad(), 1_100L) as ReceiptLock.Tracking
        assertEquals(0f, restarted.progress, 0.01f)
    }

    @Test
    fun resetForgetsTheState() {
        tracker.update(quad(), 0L)
        tracker.reset()

        assertTrue(tracker.update(quad(), 800L) is ReceiptLock.Tracking)
    }
}
