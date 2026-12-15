package id.fichy.camera.core.capture

import id.fichy.camera.core.api.overlay.CameraOverlayFrame

internal fun interface OverlayFrameMapper {
    fun map(frame: CameraOverlayFrame): CameraOverlayFrame

    companion object {
        val Identity = OverlayFrameMapper { frame -> frame }
    }
}
