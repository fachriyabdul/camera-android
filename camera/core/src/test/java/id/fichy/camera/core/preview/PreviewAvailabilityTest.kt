package id.fichy.camera.core.preview

import android.os.Looper
import android.view.TextureView
import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PreviewAvailabilityTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun awaitingAViewThatNeverAppearsFails() {
        val context = RuntimeEnvironment.getApplication()
        val renderer = TexturePreviewRenderer(
            context = context,
            textureView = TextureView(context),
            mainExecutor = Executor { it.run() },
            onTextureDestroyed = {},
            availableTimeoutMs = 50,
        )

        val waiting = CoroutineScope(Dispatchers.Default).async { runCatching { renderer.awaitAvailable() } }
        val deadline = System.nanoTime() + 3_000_000_000L
        while (!waiting.isCompleted && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }

        assertTrue("still waiting", waiting.isCompleted)
        assertTrue(waiting.getCompleted().exceptionOrNull() is IllegalStateException)
    }
}
