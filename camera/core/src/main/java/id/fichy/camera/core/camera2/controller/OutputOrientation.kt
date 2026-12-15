package id.fichy.camera.core.camera2.controller

import android.content.Context
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.camera2.device.CameraLensResolver
import id.fichy.camera.core.camera2.device.JpegOrientationCalculator
import id.fichy.camera.core.capture.outputDeviceDegrees
import id.fichy.camera.core.capture.turnFromPreview

internal class OutputOrientation(
    context: Context,
    lensRegistry: CameraLensResolver,
    private val cameraConfigProvider: () -> CameraConfig,
    private val deviceDegreesProvider: () -> Int?,
) {
    private val calculator = JpegOrientationCalculator(
        context = context,
        lensRegistry = lensRegistry,
        lensProvider = { cameraConfigProvider().lens },
    )

    fun jpegOrientation(): Int = calculator.jpegOrientation()

    fun outputOrientation(): Int =
        heldDegrees()?.let(::orientationWhenHeldAt) ?: calculator.jpegOrientation()

    fun outputTurn(): Int = turnFromPreview(calculator.displayDegrees(), heldDegrees())

    private fun orientationWhenHeldAt(deviceDegrees: Int): Int =
        calculator.jpegOrientation(displayDegrees = (360 - deviceDegrees) % 360)

    private fun heldDegrees(): Int? = outputDeviceDegrees(
        mode = cameraConfigProvider().outputRotation,
        deviceDegrees = deviceDegreesProvider(),
        isPortrait = { orientationWhenHeldAt(it) % 180 != 0 },
    )
}
