package id.fichy.camera.core.camera2.device

import android.content.Context
import android.view.OrientationEventListener
import id.fichy.camera.core.capture.snapDeviceDegrees

internal class DeviceOrientationTracker(context: Context) {
    @Volatile
    var degrees: Int? = null
        private set

    private val listener = object : OrientationEventListener(context) {
        override fun onOrientationChanged(orientation: Int) {
            degrees = snapDeviceDegrees(orientation, degrees)
        }
    }

    fun enable() {
        if (listener.canDetectOrientation()) listener.enable()
    }

    fun disable() {
        listener.disable()
        degrees = null
    }
}
