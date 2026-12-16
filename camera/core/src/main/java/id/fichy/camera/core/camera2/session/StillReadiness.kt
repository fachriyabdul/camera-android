package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal fun isReadyForStill(afState: Int?, aeState: Int?): Boolean {
    val focusSettled = afState != CaptureResult.CONTROL_AF_STATE_PASSIVE_SCAN &&
        afState != CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN
    val exposureSettled = aeState == null ||
        aeState == CaptureResult.CONTROL_AE_STATE_CONVERGED ||
        aeState == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED ||
        aeState == CaptureResult.CONTROL_AE_STATE_LOCKED
    return focusSettled && exposureSettled
}

internal class StillReadinessWatcher {
    private val ready = CompletableDeferred<Unit>()

    fun onState(afState: Int?, aeState: Int?) {
        if (isReadyForStill(afState, aeState)) ready.complete(Unit)
    }

    suspend fun await(timeoutMillis: Long): Boolean {
        if (ready.isCompleted) return true
        return withTimeoutOrNull(timeoutMillis) {
            ready.await()
            true
        } ?: false
    }
}

internal class StillReadinessTracker {
    private val ready = MutableStateFlow(false)
    private val lock = Any()
    private var generation = 0

    fun begin(): Int = synchronized(lock) {
        generation++
        ready.value = false
        generation
    }

    fun onState(generation: Int, afState: Int?, aeState: Int?) {
        synchronized(lock) {
            if (generation == this.generation) ready.value = isReadyForStill(afState, aeState)
        }
    }

    suspend fun await(timeoutMillis: Long): Boolean =
        withTimeoutOrNull(timeoutMillis) {
            ready.first { it }
            true
        } ?: false
}
