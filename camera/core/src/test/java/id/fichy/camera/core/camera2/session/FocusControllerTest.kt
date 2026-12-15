package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.recording.MediaRecorderController
import id.fichy.camera.core.state.CameraStateStore
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowCameraCharacteristics

@RunWith(RobolectricTestRunner::class)
class FocusControllerTest {
    private val store = CameraStateStore()
    private val directExecutor = Executor { it.run() }

    private fun controller(characteristics: CameraCharacteristics?): FocusController {
        val context = RuntimeEnvironment.getApplication()
        val handler = Handler(Looper.getMainLooper())
        val renderer = TexturePreviewRenderer(context, TextureView(context), directExecutor, {})
        val resources = Camera2SessionResources(MediaRecorderController(context) { 0 })
        val factory = Camera2SessionFactory(
            context.getSystemService(CameraManager::class.java),
            handler,
            directExecutor,
        )
        val preview = PreviewSessionController(
            resources,
            renderer,
            factory,
            handler,
            { characteristics },
            { CameraStreamConfig() },
        )
        return FocusController(resources, preview, renderer, { characteristics }, { false }, store)
    }

    private val unavailable = CameraResult.Failure(CameraError.FocusUnavailable)

    @Test
    fun lockWithoutCharacteristicsFails() {
        assertEquals(unavailable, controller(null).lock())
        assertEquals(FocusState.Idle, store.state.value.focus)
    }

    @Test
    fun lockWithoutFocusSupportFails() {
        val characteristics = ShadowCameraCharacteristics.newCameraCharacteristics()

        assertEquals(unavailable, controller(characteristics).lock())
        assertEquals(FocusState.Idle, store.state.value.focus)
    }

    @Test
    fun focusAtWithoutFocusSupportFails() = runBlocking {
        val characteristics = ShadowCameraCharacteristics.newCameraCharacteristics()

        assertEquals(unavailable, controller(characteristics).focusAt(0.5f, 0.5f))
        assertEquals(FocusState.Idle, store.state.value.focus)
    }
}
