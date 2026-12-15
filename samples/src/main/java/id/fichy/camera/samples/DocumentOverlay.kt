package id.fichy.camera.samples

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.PreviewContentRect
import id.fichy.camera.document.coverContentRect
import id.fichy.camera.document.toViewPoints

private val trackingColor = Color(0xFFFFC107)
private val lockedColor = Color(0xFF4CAF50)

@Composable
internal fun DocumentOverlay(snapshot: ScanSnapshot?) {
    val shown = snapshot ?: return
    val (quad, color) = when (val lock = shown.lock) {
        is DocumentLock.Locked -> lock.quad to lockedColor
        is DocumentLock.Tracking -> lock.quad to trackingColor
        DocumentLock.Searching -> return
    }
    Canvas(Modifier.fillMaxSize()) {
        val content = coverContentRect(size.width, size.height, shown.previewAspect) ?: return@Canvas
        drawPath(quadPath(quad, content), color, style = Stroke(width = 6f))
    }
}

private fun quadPath(quad: NormalizedQuad, content: PreviewContentRect): Path {
    val points: List<Offset> = quad.toViewPoints(content)
    return Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
}
