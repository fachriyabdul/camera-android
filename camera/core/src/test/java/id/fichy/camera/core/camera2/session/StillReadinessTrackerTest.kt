package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillReadinessTrackerTest {
    private val tracker = StillReadinessTracker()
    private val focused = CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED
    private val converged = CaptureResult.CONTROL_AE_STATE_CONVERGED

    @Test
    fun aSettledResultOfTheCurrentGenerationIsReady() = runBlocking {
        val generation = tracker.begin()

        tracker.onState(generation, focused, converged)

        assertTrue(tracker.await(100))
    }

    @Test
    fun nothingIsReadyBeforeAResultArrives() = runBlocking {
        tracker.begin()

        assertFalse(tracker.await(50))
    }

    @Test
    fun resultsOfAnOlderGenerationAreIgnored() = runBlocking {
        val older = tracker.begin()
        val current = tracker.begin()

        tracker.onState(older, focused, converged)

        assertFalse(tracker.await(50))
        tracker.onState(current, focused, converged)
        assertTrue(tracker.await(100))
    }

    @Test
    fun beginningAgainForgetsEarlierReadiness() = runBlocking {
        tracker.onState(tracker.begin(), focused, converged)
        assertTrue(tracker.await(100))

        tracker.begin()

        assertFalse(tracker.await(50))
    }

    @Test
    fun scanningAfterReadyIsNotReadyAnymore() = runBlocking {
        val generation = tracker.begin()
        tracker.onState(generation, focused, converged)

        tracker.onState(generation, CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN, converged)

        assertFalse(tracker.await(50))
    }

    @Test
    fun waitingEndsWhenAResultSettlesLater() = runBlocking {
        val generation = tracker.begin()
        val waiter = Thread {
            Thread.sleep(50)
            tracker.onState(generation, focused, converged)
        }
        waiter.start()

        assertTrue(tracker.await(2_000))
        waiter.join()
    }
}
