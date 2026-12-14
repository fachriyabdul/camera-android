package id.fichy.core.image

import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExifRotationTest {

    @Test
    fun `an unreadable exif block means no rotation`() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("broken")
        }

        assertEquals(0f, exifRotationDegrees(broken), 0f)
    }

    @Test
    fun `a stream without exif data means no rotation`() {
        assertEquals(0f, exifRotationDegrees("plain text".byteInputStream()), 0f)
    }
}
