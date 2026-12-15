package id.fichy.camera.core.capture

import android.graphics.Rect
import android.view.TextureView
import android.view.View
import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.api.overlay.CameraOverlayFrameProvider

internal fun viewOverlayFrameProvider(
    textureView: TextureView,
    overlay: View,
): CameraOverlayFrameProvider = CameraOverlayFrameProvider {
    mapViewOverlayToTextureFrame(textureView, overlay)
}

internal fun mapOverlayFrameToImageCrop(
    textureView: TextureView,
    overlayFrame: CameraOverlayFrame?,
    imageWidth: Int,
    imageHeight: Int,
): Rect? =
    mapOverlayFrameToImageCrop(
        overlayFrame = overlayFrame,
        textureWidth = textureView.width,
        textureHeight = textureView.height,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )?.toAndroidRect()

internal fun mapOverlayFrameToImageCrop(
    textureView: TextureView,
    overlay: View,
    imageWidth: Int,
    imageHeight: Int,
): Rect? =
    mapOverlayFrameToImageCrop(
        textureView = textureView,
        overlayFrame = mapViewOverlayToTextureFrame(textureView, overlay),
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )

private fun mapViewOverlayToTextureFrame(
    textureView: TextureView,
    overlay: View,
): CameraOverlayFrame? {
    val textureLocation = IntArray(2)
    val overlayLocation = IntArray(2)
    textureView.getLocationOnScreen(textureLocation)
    overlay.getLocationOnScreen(overlayLocation)

    return CameraOverlayFrame(
        (overlayLocation[0] - textureLocation[0]).toFloat(),
        (overlayLocation[1] - textureLocation[1]).toFloat(),
        (overlayLocation[0] - textureLocation[0] + overlay.width).toFloat(),
        (overlayLocation[1] - textureLocation[1] + overlay.height).toFloat(),
    )
}
