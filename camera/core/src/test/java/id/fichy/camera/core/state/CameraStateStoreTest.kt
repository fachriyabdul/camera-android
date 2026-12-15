package id.fichy.camera.core.state

import id.fichy.camera.core.api.config.BackgroundRecordingMode
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.state.CameraEngineStatus
import id.fichy.camera.core.api.state.RecordingProgress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraStateStoreTest {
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
