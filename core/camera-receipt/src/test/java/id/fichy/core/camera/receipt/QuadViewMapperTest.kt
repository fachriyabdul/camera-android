package id.fichy.core.camera.receipt

import androidx.compose.ui.geometry.Offset
import id.fichy.core.camera.api.analysis.NormalizedPoint
import id.fichy.core.camera.api.analysis.NormalizedQuad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuadViewMapperTest {

    @Test
    fun coverFillsTheViewWhenAspectsMatch() {
        val rect = coverContentRect(viewWidth = 900f, viewHeight = 1600f, contentAspect = 900f / 1600f)!!

        assertEquals(0f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
        assertEquals(900f, rect.width, 0.01f)
        assertEquals(1600f, rect.height, 0.01f)
    }

    @Test
    fun coverOverflowsHeightForAWiderViewThanContent() {
        val rect = coverContentRect(viewWidth = 1000f, viewHeight = 1000f, contentAspect = 0.5f)!!

        assertEquals(1000f, rect.width, 0.01f)
        assertEquals(2000f, rect.height, 0.01f)
        assertEquals(0f, rect.left, 0.01f)
        assertEquals(-500f, rect.top, 0.01f)
    }

    @Test
    fun coverOverflowsWidthForATallerViewThanContent() {
        val rect = coverContentRect(viewWidth = 1000f, viewHeight = 2000f, contentAspect = 1f)!!

        assertEquals(2000f, rect.width, 0.01f)
        assertEquals(2000f, rect.height, 0.01f)
        assertEquals(-500f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
    }

    @Test
    fun rejectsInvalidInput() {
        assertNull(coverContentRect(0f, 100f, 1f))
        assertNull(coverContentRect(100f, 100f, 0f))
        assertNull(coverContentRect(100f, 100f, Float.NaN))
    }

    @Test
    fun mapsNormalizedCornersIntoTheContentRect() {
        val quad = NormalizedQuad(
            topLeft = NormalizedPoint(0.25f, 0.5f),
            topRight = NormalizedPoint(0.75f, 0.5f),
            bottomRight = NormalizedPoint(0.75f, 1f),
            bottomLeft = NormalizedPoint(0.25f, 1f),
        )
        val content = PreviewContentRect(left = -100f, top = 10f, width = 1000f, height = 2000f)

        val points = quad.toViewPoints(content)

        assertEquals(Offset(150f, 1010f), points[0])
        assertEquals(Offset(650f, 1010f), points[1])
        assertEquals(Offset(650f, 2010f), points[2])
        assertEquals(Offset(150f, 2010f), points[3])
    }
}
