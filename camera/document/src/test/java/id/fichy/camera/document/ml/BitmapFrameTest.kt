package id.fichy.camera.document.ml

import android.graphics.Bitmap
import android.graphics.Color
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.analysis.PerspectiveCropper
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BitmapFrameTest {

    private fun bitmap(width: Int, height: Int, color: (Int, Int) -> Int): Bitmap =
        Bitmap.createBitmap(IntArray(width * height) { color(it % width, it / width) }, width, height, Bitmap.Config.ARGB_8888)

    @Test
    fun aLargePhotoIsShrunkToTheModelInputKeepingItsAspect() {
        val frame = frameOf(bitmap(1024, 2048) { _, _ -> Color.WHITE })

        assertEquals(128 to 256, frame.width to frame.height)
        assertEquals(0.5f, frame.previewAspect, 0.001f)
    }

    @Test
    fun aSmallImageKeepsItsSizeAndPixels() {
        val frame = frameOf(bitmap(40, 20) { x, _ -> if (x < 20) Color.RED else Color.BLUE })

        assertEquals(40 to 20, frame.width to frame.height)
        assertEquals(Color.RED, frame.argb!![0])
        assertEquals(Color.BLUE, frame.argb!![39])
    }

    @Test
    fun fineDetailIsAveragedInsteadOfSkipped() {
        val frame = frameOf(bitmap(2048, 2048) { x, _ -> if (x % 8 == 0) Color.BLACK else Color.WHITE })

        val levels = frame.argb!!.map { Color.red(it) }
        assertTrue(levels.all { abs(it - 223) <= 4 })
    }

    @Test
    fun theSourceBitmapStaysUsable() {
        val source = bitmap(1024, 1024) { _, _ -> Color.GREEN }

        frameOf(source)

        assertEquals(false, source.isRecycled)
    }

    @Test
    fun aDetectedQuadCanBeCroppedOutOfTheBitmap() {
        val source = bitmap(400, 400) { x, y -> if (x in 100 until 300 && y in 50 until 350) Color.WHITE else Color.BLACK }
        val quad = NormalizedQuad(
            topLeft = NormalizedPoint(0.25f, 0.125f),
            topRight = NormalizedPoint(0.75f, 0.125f),
            bottomRight = NormalizedPoint(0.75f, 0.875f),
            bottomLeft = NormalizedPoint(0.25f, 0.875f),
        )

        val cropped = PerspectiveCropper.crop(source, quad)!!

        assertEquals(200 to 300, cropped.width to cropped.height)
        assertEquals(Color.WHITE, cropped.getPixel(5, 5))
        assertEquals(Color.WHITE, cropped.getPixel(194, 294))
    }
}
