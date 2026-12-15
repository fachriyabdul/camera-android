package id.fichy.camera.core.preview

import android.graphics.Matrix
import android.graphics.RectF

internal fun previewTransformMatrix(
    viewWidth: Int,
    viewHeight: Int,
    transform: PreviewTransform,
): Matrix {
    val matrix = Matrix()
    val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
    val bufferRect = RectF(0f, 0f, transform.bufferWidth, transform.bufferHeight)
    val centerX = viewRect.centerX()
    val centerY = viewRect.centerY()

    bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
    matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
    matrix.postScale(transform.scale, transform.scale, centerX, centerY)
    if (transform.rotationDegrees != 0f) {
        matrix.postRotate(transform.rotationDegrees, centerX, centerY)
    }
    return matrix
}
