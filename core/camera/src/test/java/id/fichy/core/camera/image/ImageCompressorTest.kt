package id.fichy.core.camera.image

import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import java.io.IOException
import kotlin.random.Random
import org.junit.Assert.assertEquals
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
class ImageCompressorTest {

    private val context = RuntimeEnvironment.getApplication()

    private fun noisyBitmap(size: Int): Bitmap {
        val random = Random(11)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            setPixels(IntArray(size * size) { random.nextInt() or ALPHA_OPAQUE }, 0, size, 0, 0, size, size)
        }
    }

    @Test
    fun `without a limit the bitmap is written once at the requested quality`() {
        val file = File(context.cacheDir, "plain.jpg")

        val result = ImageCompressor.compressToUri(context, noisyBitmap(200), Uri.fromFile(file), 95, null)

        assertTrue(result.isSuccess)
        assertTrue(file.length() > 0)
    }

    @Test
    fun `a size limit lowers the quality until the file fits`() {
        val bitmap = noisyBitmap(300)
        val unlimited = ImageCompressor.compressedBytes(bitmap, 95, null)
        val limitKb = (unlimited.size / 1024L) / 2

        val limited = ImageCompressor.compressedBytes(bitmap, 95, limitKb)

        assertTrue(limited.size <= limitKb * 1024L)
        assertTrue(limited.size < unlimited.size)
    }

    @Test
    fun `an impossible limit fails and leaves the target unchanged`() {
        val file = File(context.cacheDir, "tiny.jpg")
        file.writeText("keep")

        val result = ImageCompressor.compressToUri(context, noisyBitmap(300), Uri.fromFile(file), 95, 1L)

        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals("keep", file.readText())
    }

    private companion object {
        const val ALPHA_OPAQUE = 0xFF000000.toInt()
    }
}
