package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureRequest
import id.fichy.camera.core.focus.FocusRegion

internal data class FocusSetting(
    val region: FocusRegion? = null,
    val locked: Boolean = false,
) {
    fun afMode(default: Int): Int =
        if (locked) CaptureRequest.CONTROL_AF_MODE_AUTO else default
}
