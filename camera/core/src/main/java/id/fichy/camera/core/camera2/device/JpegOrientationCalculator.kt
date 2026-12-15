package id.fichy.camera.core.camera2.device

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.view.Surface
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.preview.displayRotation

internal class JpegOrientationCalculator(
    private val context: Context,
    private val lensRegistry: CameraLensResolver,
    private val lensProvider: () -> CameraLens,
) {
    fun displayDegrees(): Int = when (context.displayRotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    fun jpegOrientation(displayDegrees: Int = displayDegrees()): Int {
        val chars = lensRegistry.characteristics(lensProvider()) ?: return 0
        val sensor = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: return 0
        val front = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        return if (front) (sensor + displayDegrees + 360) % 360 else (sensor - displayDegrees + 360) % 360
    }
}
