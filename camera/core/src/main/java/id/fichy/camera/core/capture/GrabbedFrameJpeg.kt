package id.fichy.camera.core.capture

import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import id.fichy.camera.core.camera2.session.GrabbedFrame
import java.io.ByteArrayOutputStream

private const val INTERMEDIATE_JPEG_QUALITY = 100

internal fun GrabbedFrame.toJpeg(): ByteArray {
    val out = ByteArrayOutputStream(nv21.size / 4)
    YuvImage(nv21, ImageFormat.NV21, width, height, null)
        .compressToJpeg(Rect(0, 0, width, height), INTERMEDIATE_JPEG_QUALITY, out)
    return out.toByteArray()
}
