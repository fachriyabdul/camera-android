package id.fichy.camera.core.api.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class CacheDirOutputStoreTest {
    private val context = RuntimeEnvironment.getApplication()
    private val store = CacheDirOutputStore(context, "test-out")

    @Test
    fun commitMovesPartFileToFinalName() {
        val pending = store.create("a.jpg", "image/jpeg")
        File(pending.uri.path!!).writeText("data")

        val media = pending.commit()

        assertEquals("a.jpg", media.displayName)
        assertEquals("image/jpeg", media.mimeType)
        assertEquals(4L, media.sizeBytes)
        assertTrue(File(media.uri.path!!).exists())
        assertFalse(File(pending.uri.path!!).exists())
    }

    @Test
    fun abortDeletesPartFile() {
        val pending = store.create("b.mp4", "video/mp4")
        pending.abort()
        assertFalse(File(pending.uri.path!!).exists())
    }

    @Test
    fun rejectsNamesThatEscapeTheDirectory() {
        for (name in listOf("../x.jpg", "a/b.jpg", "..", " ")) {
            try {
                store.create(name, "image/jpeg")
                fail("accepted $name")
            } catch (_: IllegalArgumentException) {
            }
        }
    }
}
