package id.fichy.core.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JpegImageEncoderTest {

    private val context = RuntimeEnvironment.getApplication()
    private val encoder = JpegImageEncoder(context)

    private fun jpegFile(width: Int, height: Int, noisy: Boolean = false): File {
        val file = File(context.cacheDir, "photo-$width-$height-$noisy.jpg")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (noisy) {
            val random = Random(7)
            bitmap.setPixels(IntArray(width * height) { random.nextInt() or ALPHA_OPAQUE }, 0, width, 0, 0, width, height)
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file
    }

    @Test
    fun `a large photo is shrunk to the maximum side and stays a jpeg`() = runBlocking {
        val bytes = encoder.encode(jpegFile(3200, 2000).toURI().toString(), maxSide = 1600, quality = 80)

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull(decoded)
        assertEquals(1600, maxOf(decoded.width, decoded.height))
        assertEquals(1000, minOf(decoded.width, decoded.height))
    }

    @Test
    fun `a small photo keeps its size`() = runBlocking {
        val bytes = encoder.encode(jpegFile(800, 600).toURI().toString(), maxSide = 1600, quality = 80)

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(800, decoded.width)
        assertEquals(600, decoded.height)
    }

    @Test
    fun `a lower quality gives a smaller file`() = runBlocking {
        val uri = jpegFile(400, 300, noisy = true).toURI().toString()

        val high = encoder.encode(uri, maxSide = 1600, quality = 95)
        val low = encoder.encode(uri, maxSide = 1600, quality = 20)

        assertTrue(low.size < high.size)
    }

    @Test
    fun `a file that is not an image is an IOException`() = runBlocking {
        val file = File(context.cacheDir, "not-an-image.jpg").apply { writeText("plain text") }

        try {
            encoder.encode(file.toURI().toString(), maxSide = 1600, quality = 80)
            throw AssertionError("expected an IOException")
        } catch (failure: IOException) {
            assertTrue(failure.message.orEmpty().isNotEmpty())
        }
    }

    @Test
    fun `a missing file is an IOException`() = runBlocking {
        try {
            encoder.encode(File(context.cacheDir, "missing.jpg").toURI().toString(), maxSide = 1600, quality = 80)
            throw AssertionError("expected an IOException")
        } catch (failure: IOException) {
            assertTrue(failure.message.orEmpty().isNotEmpty())
        }
    }
}

private const val ALPHA_OPAQUE = 0xFF000000.toInt()
