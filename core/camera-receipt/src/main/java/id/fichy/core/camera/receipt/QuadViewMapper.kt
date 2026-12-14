package id.fichy.core.camera.receipt

import androidx.compose.ui.geometry.Offset
import id.fichy.core.camera.api.analysis.NormalizedQuad
import kotlin.math.max

data class PreviewContentRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

fun coverContentRect(viewWidth: Float, viewHeight: Float, contentAspect: Float): PreviewContentRect? {
    if (viewWidth <= 0f || viewHeight <= 0f || contentAspect <= 0f || !contentAspect.isFinite()) return null
    val scale = max(viewWidth / contentAspect, viewHeight)
    val width = contentAspect * scale
    return PreviewContentRect(
        left = (viewWidth - width) / 2f,
        top = (viewHeight - scale) / 2f,
        width = width,
        height = scale,
    )
}

fun NormalizedQuad.toViewPoints(content: PreviewContentRect): List<Offset> =
    points.map { point ->
        Offset(
            x = content.left + point.x * content.width,
            y = content.top + point.y * content.height,
        )
    }
