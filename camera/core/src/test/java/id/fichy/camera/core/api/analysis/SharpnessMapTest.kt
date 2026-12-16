package id.fichy.camera.core.api.analysis

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class SharpnessMapTest {
    private val width = 96
    private val height = 128

    private fun blocks(width: Int, height: Int, size: Int = 3): ByteArray {
        val random = Random(7)
        val cells = Array(height / size + 1) { IntArray(width / size + 1) { 40 + random.nextInt(180) } }
        return ByteArray(width * height) { cells[it / width / size][it % width / size].toByte() }
    }

    private fun boxBlur(luma: ByteArray, radius: Int): ByteArray = ByteArray(luma.size) { index ->
        val x = index % width
        val y = index / width
        var sum = 0
        var count = 0
        for (dy in -radius..radius) for (dx in -radius..radius) {
            val nx = x + dx
            val ny = y + dy
            if (nx in 0 until width && ny in 0 until height) {
                sum += luma[ny * width + nx].toInt() and 0xFF
                count++
            }
        }
        (sum / count).toByte()
    }

    private fun median(map: SharpnessMap): Float =
        map.values.filter { !it.isNaN() }.sorted().let { it[it.size / 2] }

    private fun map(columns: Int, rows: Int, vararg values: Float) = SharpnessMap(columns, rows, values)

    @Test
    fun sharpBlocksScoreHigherThanBlurredOnes() {
        val sharp = blocks(width, height)

        val sharpScore = median(SharpnessMap.of(sharp, width, height, columns = 2, rows = 2))
        val blurredScore = median(SharpnessMap.of(boxBlur(sharp, 3), width, height, columns = 2, rows = 2))

        assertTrue("sharp $sharpScore blurred $blurredScore", sharpScore > 3 * blurredScore)
    }

    @Test
    fun scoreIgnoresBrightnessScale() {
        val sharp = blocks(width, height)
        val dimmed = ByteArray(sharp.size) { ((sharp[it].toInt() and 0xFF) / 2).toByte() }

        val bright = SharpnessMap.of(sharp, width, height, columns = 2, rows = 2)
        val dark = SharpnessMap.of(dimmed, width, height, columns = 2, rows = 2)

        for (index in bright.values.indices) {
            assertEquals(bright.values[index], dark.values[index], bright.values[index] * 0.1f)
        }
    }

    @Test
    fun flatTilesAreNull() {
        val flat = ByteArray(width * height) { 100 }

        val result = SharpnessMap.of(flat, width, height, columns = 2, rows = 2)

        for (row in 0 until 2) for (column in 0 until 2) assertNull(result.at(column, row))
    }

    @Test
    fun textureIsScoredPerTile() {
        val textured = blocks(width, height)
        val half = ByteArray(width * height) { if (it % width < width / 2) 100 else textured[it] }

        val result = SharpnessMap.of(half, width, height, columns = 2, rows = 2)

        for (row in 0 until 2) {
            assertNull(result.at(0, row))
            assertNotNull(result.at(1, row))
        }
    }

    @Test
    fun rejectsAValueCountThatDoesNotMatchTheGrid() {
        assertThrows(IllegalArgumentException::class.java) { SharpnessMap(2, 2, FloatArray(3)) }
    }

    @Test
    fun rotationMovesTilesClockwise() {
        val pair = map(2, 1, 1f, 2f)

        assertArrayEquals(floatArrayOf(1f, 2f), pair.rotated(90).values, 0f)
        assertEquals(1, pair.rotated(90).columns)
        assertEquals(2, pair.rotated(90).rows)
        assertArrayEquals(floatArrayOf(2f, 1f), pair.rotated(180).values, 0f)
        assertEquals(2, pair.rotated(180).columns)
        assertArrayEquals(floatArrayOf(2f, 1f), pair.rotated(270).values, 0f)
        assertEquals(1, pair.rotated(270).columns)
        assertArrayEquals(pair.values, pair.rotated(0).values, 0f)
    }

    @Test
    fun rotationOfASquareGridTurnsClockwiseAndKeepsGaps() {
        val square = map(2, 2, 1f, 2f, 3f, Float.NaN)

        val turned = square.rotated(90)

        assertEquals(3f, turned.at(0, 0)!!, 0f)
        assertEquals(1f, turned.at(1, 0)!!, 0f)
        assertNull(turned.at(0, 1))
        assertEquals(2f, turned.at(1, 1)!!, 0f)
    }

    @Test
    fun rotationNormalizesNegativeAndLargeAngles() {
        val pair = map(2, 1, 1f, 2f)

        assertArrayEquals(pair.rotated(270).values, pair.rotated(-90).values, 0f)
        assertArrayEquals(pair.rotated(90).values, pair.rotated(450).values, 0f)
    }

    @Test
    fun uprightMapFollowsTheDocumentWhenTheSensorIsTurned() {
        val rawWidth = 128
        val rawHeight = 96
        val textured = blocks(rawWidth, rawHeight)
        val leftHalfTextured = ByteArray(rawWidth * rawHeight) { if (it % rawWidth < rawWidth / 2) textured[it] else 100 }

        val clockwise = uprightSharpness(leftHalfTextured, rawWidth, rawHeight, 90)
        val counterClockwise = uprightSharpness(leftHalfTextured, rawWidth, rawHeight, 270)

        assertEquals(12, clockwise.columns)
        assertEquals(16, clockwise.rows)
        for (column in 0 until 12) {
            for (row in 0 until 8) {
                assertNotNull(clockwise.at(column, row))
                assertNull(clockwise.at(column, row + 8))
                assertNull(counterClockwise.at(column, row))
                assertNotNull(counterClockwise.at(column, row + 8))
            }
        }
    }
}
