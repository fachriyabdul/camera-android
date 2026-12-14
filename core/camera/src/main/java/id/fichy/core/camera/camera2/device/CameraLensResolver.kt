package id.fichy.core.camera.camera2.device

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import id.fichy.core.camera.api.state.CameraLens

internal class CameraLensResolver(
    private val cameraManager: CameraManager,
) {
    private val frontId by lazy { findByFacing(CameraCharacteristics.LENS_FACING_FRONT) }
    private val backId by lazy { findByFacing(CameraCharacteristics.LENS_FACING_BACK) }

    fun idFor(lens: CameraLens): String? = when (lens) {
        CameraLens.Front -> frontId
        CameraLens.Back -> backId
    }

    fun availableLenses(): Set<CameraLens> {
        val lenses = mutableSetOf<CameraLens>()
        if (backId != null) lenses += CameraLens.Back
        if (frontId != null) lenses += CameraLens.Front
        return lenses
    }

    fun characteristics(id: String): CameraCharacteristics =
        cameraManager.getCameraCharacteristics(id)

    fun characteristics(lens: CameraLens): CameraCharacteristics? =
        idFor(lens)?.let { id ->
            runCatching { cameraManager.getCameraCharacteristics(id) }.getOrNull()
        }

    private fun findByFacing(facing: Int): String? = runCatching {
        cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == facing
        }
    }.getOrNull()
}
