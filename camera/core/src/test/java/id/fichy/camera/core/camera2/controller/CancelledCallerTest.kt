package id.fichy.camera.core.camera2.controller

import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraEngineFactory
import id.fichy.camera.core.api.result.CameraResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CancelledCallerTest {
    @Test
    fun stopPreviewCompletesFromCancelledCaller() {
        assertCompletesWhenCancelled { stopPreview() }
    }

    @Test
    fun releaseCompletesFromCancelledCaller() {
        assertCompletesWhenCancelled { release() }
    }

    private fun assertCompletesWhenCancelled(command: suspend CameraEngine.() -> CameraResult<Unit>) = runBlocking {
        val engine = CameraEngineFactory.create(RuntimeEnvironment.getApplication())
        var result: CameraResult<Unit>? = null
        val caller = launch(Dispatchers.Default, CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                result = engine.command()
            }
        }
        caller.cancelAndJoin()
        assertEquals(CameraResult.Success(Unit), result)
    }
}
