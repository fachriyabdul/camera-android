package id.fichy.core.image

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSizingTest {

    @Test
    fun `a wide image is scaled to the maximum width`() {
        assertEquals(1600 to 1200, scaledSize(4000, 3000, 1600))
    }

    @Test
    fun `a tall image is scaled to the maximum height`() {
        assertEquals(1200 to 1600, scaledSize(3000, 4000, 1600))
    }

    @Test
    fun `a small image is never upscaled`() {
        assertEquals(800 to 600, scaledSize(800, 600, 1600))
    }

    @Test
    fun `a very thin image keeps at least one pixel`() {
        assertEquals(1600 to 1, scaledSize(100000, 10, 1600))
    }

    @Test
    fun `the sample size keeps the decoded image at least as large as the maximum side`() {
        assertEquals(1, sampleSizeFor(1000, 800, 1600))
        assertEquals(1, sampleSizeFor(3199, 2000, 1600))
        assertEquals(2, sampleSizeFor(3200, 2000, 1600))
        assertEquals(4, sampleSizeFor(6400, 4000, 1600))
    }
}
