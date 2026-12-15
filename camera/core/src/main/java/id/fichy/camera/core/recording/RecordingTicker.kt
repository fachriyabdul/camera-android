package id.fichy.camera.core.recording

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class RecordingTicker(
    private val scope: CoroutineScope,
    private val tickMs: Long = 250L,
) {
    private var job: Job? = null

    fun start(shouldTick: () -> Boolean, onTick: suspend () -> Unit) {
        stop()
        job = scope.launch {
            while (isActive && shouldTick()) {
                onTick()
                delay(tickMs)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
