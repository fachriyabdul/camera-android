package id.fichy.camera.core.concurrency

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import java.util.concurrent.Executor
import kotlin.coroutines.CoroutineContext

internal class CameraThreadContext(
    context: Context,
    threadName: String = "CamBg",
) {
    private val backgroundThread = HandlerThread(threadName).apply { start() }
    private val job = SupervisorJob()

    val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    val backgroundHandler: Handler = Handler(backgroundThread.looper)
    val dispatcher: CoroutineContext = backgroundHandler.asCoroutineDispatcher()
    val scope: CoroutineScope = CoroutineScope(job + dispatcher)

    fun shutdown() {
        scope.cancel()
        backgroundThread.quitSafely()
    }
}
