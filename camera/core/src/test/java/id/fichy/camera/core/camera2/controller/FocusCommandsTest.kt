package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraEngineFactory
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FocusCommandsTest {
    private fun engine(): CameraEngine = CameraEngineFactory.create(RuntimeEnvironment.getApplication())

    @Test
    fun focusCommandsWithoutPreviewFail() = runBlocking {
        val engine = engine()
        val expected = CameraResult.Failure(CameraError.CameraUnavailable)

        assertEquals(expected, engine.focusAt(0.5f, 0.5f))
        assertEquals(expected, engine.lockFocus())
        assertEquals(expected, engine.unlockFocus())
    }

    @Test
    fun focusCommandsAfterReleaseFail() = runBlocking {
        val engine = engine()
        engine.release()
        val expected = CameraResult.Failure(CameraError.CameraUnavailable)

        assertEquals(expected, engine.focusAt(0.5f, 0.5f))
        assertEquals(expected, engine.lockFocus())
        assertEquals(expected, engine.unlockFocus())
    }
}
