package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureResult

internal enum class FocusOutcome {
    Focused,
    NotFocused,
}

internal class AutofocusWatcher {
    private var triggerFrame: Long? = null

    fun onTriggerStarted(frameNumber: Long) {
        triggerFrame = frameNumber
    }

    fun onResult(frameNumber: Long, afState: Int?): FocusOutcome? {
        val trigger = triggerFrame ?: return null
        if (frameNumber < trigger) return null
        return when (afState) {
            CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED -> FocusOutcome.Focused
            CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED -> FocusOutcome.NotFocused
            else -> null
        }
    }
}
