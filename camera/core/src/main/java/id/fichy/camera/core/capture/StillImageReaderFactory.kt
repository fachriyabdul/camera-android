package id.fichy.camera.core.capture

import android.graphics.ImageFormat
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.Looper

internal fun newStillImageReader(width: Int, height: Int, listener: (Image) -> Unit): ImageReader =
    ImageReader.newInstance(width, height, ImageFormat.JPEG, 2).apply {
        setOnImageAvailableListener(
            { reader -> reader.acquireNextImage()?.let(listener) },
            Handler(Looper.myLooper() ?: Looper.getMainLooper()),
        )
    }
