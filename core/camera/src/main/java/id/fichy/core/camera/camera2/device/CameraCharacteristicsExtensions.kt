package id.fichy.core.camera.camera2.device

import android.hardware.camera2.CameraCharacteristics
import android.os.Build

internal fun CameraCharacteristics.hardwareMaxZoomRatio(): Float? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.upper
    } else {
        get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)
    }

internal fun CameraCharacteristics.hardwareLevel(): Int =
    get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        ?: CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED

internal fun CameraCharacteristics.isFrontFacing(): Boolean =
    get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
