package id.fichy.camera.core.state

import id.fichy.camera.core.api.config.BackgroundRecordingMode
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.core.api.state.RecordingProgress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraStateStoreTest {
    @Test
    fun focusChangedUpdatesState() {
        val store = CameraStateStore()

        store.focusChanged(FocusState.Locked(0.2f, 0.3f))

        assertEquals(FocusState.Locked(0.2f, 0.3f), store.state.value.focus)
    }

    @Test
    fun previewingKeepsFocusSoResumeDoesNotLoseTheLock() {
        val store = CameraStateStore()
        store.focusChanged(FocusState.Locked(0.2f, 0.3f))

        store.previewing(CameraConfig(), emptySet())

        assertEquals(FocusState.Locked(0.2f, 0.3f), store.state.value.focus)
    }

    @Test
    fun terminalFailureResetsFocusToIdle() = runBlocking {
        val store = CameraStateStore()
        store.focusChanged(FocusState.Locked(0.2f, 0.3f))

        store.failure(CameraError.CameraUnavailable, terminal = true)

        assertEquals(FocusState.Idle, store.state.value.focus)
    }

    @Test
    fun nonTerminalFailureKeepsFocus() = runBlocking {
        val store = CameraStateStore()
        store.focusChanged(FocusState.Locked(0.2f, 0.3f))

        store.failure(CameraError.CaptureFailed)

        assertEquals(FocusState.Locked(0.2f, 0.3f), store.state.value.focus)
    }

    @Test
    fun startingResetsFocusToIdle() {
        val store = CameraStateStore()
        store.focusChanged(FocusState.Focused(0.5f, 0.5f))

        store.starting(CameraConfig(), emptySet())

        assertEquals(FocusState.Idle, store.state.value.focus)
    }

    @Test
    fun backgroundRecordingDefaultsToDiscard() {
        assertEquals(BackgroundRecordingMode.Discard, CameraConfig().backgroundRecording)
    }

    @Test
    fun finishingAPausedRecordingKeepsTheCameraStatus() = runBlocking {
        val store = CameraStateStore()
        store.recordingPaused(RecordingProgress(displayName = "a.mp4"))
        assertTrue(store.state.value.recording!!.isPaused)

        store.recordingCanceled(emitEvent = false)

        assertEquals(CameraEngineStatus.Idle, store.state.value.status)
        assertNull(store.state.value.recording)
    }
}
