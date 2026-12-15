package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutofocusWatcherTest {
    private val focused = CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED
    private val notFocused = CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED

    @Test
    fun resultBeforeTriggerIsIgnored() {
        assertNull(AutofocusWatcher().onResult(5, focused))
    }

    @Test
    fun resultFromEarlierFrameIsIgnored() {
        val watcher = AutofocusWatcher()
        watcher.onTriggerStarted(10)

        assertNull(watcher.onResult(9, focused))
    }

    @Test
    fun focusedLockedAfterTriggerIsFocused() {
        val watcher = AutofocusWatcher()
        watcher.onTriggerStarted(10)

        assertEquals(FocusOutcome.Focused, watcher.onResult(10, focused))
    }

    @Test
    fun notFocusedLockedAfterTriggerIsNotFocused() {
        val watcher = AutofocusWatcher()
        watcher.onTriggerStarted(10)

        assertEquals(FocusOutcome.NotFocused, watcher.onResult(11, notFocused))
    }

    @Test
    fun scanningAndMissingStatesAreInconclusive() {
        val watcher = AutofocusWatcher()
        watcher.onTriggerStarted(10)

        assertNull(watcher.onResult(11, CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN))
        assertNull(watcher.onResult(12, null))
    }
}
