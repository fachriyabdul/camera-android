package id.fichy.camera.core.recording

internal class RecordingClock {
    private var accumulatedMs = 0L
    private var runningSinceMs: Long? = null

    fun start(nowMs: Long) {
        accumulatedMs = 0L
        runningSinceMs = nowMs
    }

    fun pause(nowMs: Long) {
        accumulatedMs = elapsed(nowMs)
        runningSinceMs = null
    }

    fun resume(nowMs: Long) {
        if (runningSinceMs == null) runningSinceMs = nowMs
    }

    fun elapsed(nowMs: Long): Long = accumulatedMs + (runningSinceMs?.let { nowMs - it } ?: 0L)
}
