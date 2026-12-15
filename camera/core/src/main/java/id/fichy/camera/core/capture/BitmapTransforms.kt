package id.fichy.camera.core.capture

import android.graphics.Bitmap
import android.graphics.Matrix

internal fun orientedBitmap(src: Bitmap, rotationDegrees: Int, mirrorHorizontally: Boolean): Bitmap {
    val matrix = Matrix().apply {
        postRotate(rotationDegrees.toFloat())
        if (mirrorHorizontally) postScale(-1f, 1f, src.width / 2f, src.height / 2f)
    }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true).also {
        if (it !== src) src.recycle()
    }
}

internal fun turned(src: Bitmap, degrees: Int): Bitmap =
    if (degrees == 0) {
        src
    } else {
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

internal fun safeCrop(src: Bitmap, r: ImageCropRect): Bitmap? {
    val l = r.left.coerceIn(0, src.width - 1)
    val t = r.top.coerceIn(0, src.height - 1)
    val w = r.width.coerceAtMost(src.width - l)
    val h = r.height.coerceAtMost(src.height - t)
    if (w <= 0 || h <= 0) return null
    return Bitmap.createBitmap(src, l, t, w, h)
}
