package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillReadinessTest {
    private val passiveFocused = CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED
    private val converged = CaptureResult.CONTROL_AE_STATE_CONVERGED

    @Test
    fun settledFocusAndExposureAreReady() {
        assertTrue(isReadyForStill(passiveFocused, converged))
        assertTrue(isReadyForStill(CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED, CaptureResult.CONTROL_AE_STATE_LOCKED))
        assertTrue(isReadyForStill(CaptureResult.CONTROL_AF_STATE_INACTIVE, CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED))
    }

    @Test
    fun scanningFocusIsNotReady() {
        assertFalse(isReadyForStill(CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN, converged))
        assertFalse(isReadyForStill(CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN, converged))
    }

    @Test
    fun unsettledExposureIsNotReady() {
        assertFalse(isReadyForStill(passiveFocused, CaptureResult.CONTROL_AE_STATE_SEARCHING))
        assertFalse(isReadyForStill(passiveFocused, CaptureResult.CONTROL_AE_STATE_INACTIVE))
        assertFalse(isReadyForStill(passiveFocused, CaptureResult.CONTROL_AE_STATE_PRECAPTURE))
    }

    @Test
    fun statesTheDeviceDoesNotReportCountAsReady() {
        assertTrue(isReadyForStill(null, null))
        assertTrue(isReadyForStill(null, converged))
        assertTrue(isReadyForStill(passiveFocused, null))
    }

    @Test
    fun watcherReportsReadyOnceASettledResultArrives() = runBlocking {
        val watcher = StillReadinessWatcher()
        watcher.onState(CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN, CaptureResult.CONTROL_AE_STATE_SEARCHING)
        assertFalse(watcher.await(20))

        watcher.onState(passiveFocused, converged)

        assertTrue(watcher.await(20))
    }

    @Test
    fun watcherGivesUpAfterTheTimeout() = runBlocking {
        val watcher = StillReadinessWatcher()

        assertFalse(watcher.await(30))
    }

    @Test
    fun watcherRemembersAnEarlierSettledResult() = runBlocking {
        val watcher = StillReadinessWatcher()
        watcher.onState(passiveFocused, converged)

        assertTrue(watcher.await(0))
    }
}
