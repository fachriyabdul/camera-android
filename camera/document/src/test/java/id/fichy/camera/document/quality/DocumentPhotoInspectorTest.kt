package id.fichy.camera.document.quality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

class DocumentPhotoInspectorTest {

    private fun blocks(width: Int, height: Int, size: Int = 3): ByteArray {
        val random = Random(7)
        val cells = Array(height / size + 1) { IntArray(width / size + 1) { 40 + random.nextInt(180) } }
        return ByteArray(width * height) { cells[it / width / size][it % width / size].toByte() }
    }

    private fun constant(width: Int, height: Int, value: Int) = ByteArray(width * height) { value.toByte() }

    @Test
    fun sharpDetailIsAcceptable() {
        val quality = DocumentPhotoInspector.inspectLuma(blocks(600, 1568), 600, 1568)

        assertTrue(quality.issues.isEmpty())
        assertTrue(quality.isAcceptable)
        assertTrue(quality.sharpness!! > DocumentQualityConfig.MIN_PHOTO_SHARPNESS)
    }

    @Test
    fun landscapePhotosAreScoredToo() {
        val quality = DocumentPhotoInspector.inspectLuma(blocks(1568, 600), 1568, 600)

        assertNotNull(quality.sharpness)
        assertTrue(quality.isAcceptable)
    }

    @Test
    fun smoothContrastIsBlurry() {
        val bands = ByteArray(400 * 800) { (128 + 90 * sin(2 * PI * (it % 400) / 200)).toInt().toByte() }

        val quality = DocumentPhotoInspector.inspectLuma(bands, 400, 800)

        assertEquals(setOf(DocumentQualityIssue.Blurry), quality.issues)
        assertFalse(quality.isAcceptable)
    }

    @Test
    fun motionBlurredDetailIsBlurry() {
        val sharp = blocks(600, 1568)
        val horizontal = IntArray(sharp.size) { index ->
            val x = index % 600
            val row = index - x
            var sum = 0
            for (offset in -4..4) sum += sharp[row + (x + offset).coerceIn(0, 599)].toInt() and 0xFF
            sum / 9
        }
        val blurred = ByteArray(sharp.size) { index ->
            val x = index % 600
            val y = index / 600
            var sum = 0
            for (offset in -4..4) sum += horizontal[(y + offset).coerceIn(0, 1567) * 600 + x]
            (sum / 9).toByte()
        }

        val quality = DocumentPhotoInspector.inspectLuma(blurred, 600, 1568)

        assertEquals(setOf(DocumentQualityIssue.Blurry), quality.issues)
    }

    @Test
    fun blurAlongOneAxisIsBlurry() {
        val sharp = blocks(600, 1568)
        val verticalOnly = ByteArray(sharp.size) { index ->
            val x = index % 600
            val y = index / 600
            var sum = 0
            for (offset in -4..4) sum += sharp[(y + offset).coerceIn(0, 1567) * 600 + x].toInt() and 0xFF
            (sum / 9).toByte()
        }

        val quality = DocumentPhotoInspector.inspectLuma(verticalOnly, 600, 1568)

        assertEquals(setOf(DocumentQualityIssue.Blurry), quality.issues)
    }

    @Test
    fun aNarrowPhotoIsTooSmall() {
        val quality = DocumentPhotoInspector.inspectLuma(blocks(300, 1568), 300, 1568)

        assertEquals(setOf(DocumentQualityIssue.TooSmall), quality.issues)
    }

    @Test
    fun darkAndClippedPhotosAreReported() {
        assertEquals(setOf(DocumentQualityIssue.TooDark), DocumentPhotoInspector.inspectLuma(constant(400, 800, 20), 400, 800).issues)
        assertEquals(setOf(DocumentQualityIssue.TooBright), DocumentPhotoInspector.inspectLuma(constant(400, 800, 255), 400, 800).issues)
    }

    @Test
    fun aBlankMidGrayPhotoHasNoIssues() {
        val quality = DocumentPhotoInspector.inspectLuma(constant(400, 800, 128), 400, 800)

        assertNull(quality.sharpness)
        assertTrue(quality.isAcceptable)
    }

    @Test
    fun brightnessStatisticsAreReported() {
        val halfWhite = ByteArray(400 * 800) { if (it % 400 < 200) 255.toByte() else 100 }

        val quality = DocumentPhotoInspector.inspectLuma(halfWhite, 400, 800)

        assertEquals(177.5f, quality.meanLuma, 0.01f)
        assertEquals(0.5f, quality.clippedShare, 0.001f)
        assertTrue(DocumentQualityIssue.TooBright in quality.issues)
    }

    @Test
    fun tinyImagesAreTooSmallWithoutThrowing() {
        val quality = DocumentPhotoInspector.inspectLuma(constant(8, 8, 128), 8, 8)

        assertNull(quality.sharpness)
        assertTrue(DocumentQualityIssue.TooSmall in quality.issues)
    }

    @Test
    fun inspectionSizeCapsTheLongEdgeAndNeverEnlarges() {
        assertEquals(1568 to 784, inspectionSize(3136, 1568))
        assertEquals(1176 to 1568, inspectionSize(3000, 4000))
        assertEquals(800 to 600, inspectionSize(800, 600))
    }

    @Test
    fun lumaUsesTheRec601Weights() {
        val luma = lumaOf(intArrayOf(0xFFFF0000.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF00FF00.toInt()))

        assertEquals(listOf(76, 255, 0, 149), luma.map { it.toInt() and 0xFF })
    }
}
