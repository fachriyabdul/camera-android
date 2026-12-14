package id.fichy.core.storage.file

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import id.fichy.core.storage.file.model.FileTarget
import id.fichy.core.storage.file.model.StorageLocation
import id.fichy.core.storage.file.model.StoragePath
import id.fichy.core.storage.file.result.StorageError
import id.fichy.core.storage.file.result.StorageResult
import id.fichy.core.storage.file.result.getOrThrow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AndroidFileStorageTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val storage = AndroidFileStorage(context)

    private fun target(path: String, location: StorageLocation = StorageLocation.Private.Cache) =
        FileTarget(location, StoragePath.of(path).getOrThrow(), "image/jpeg")

    @Test
    fun commitMovesThePendingFileToItsFinalPath() {
        val pending = storage.createPending(target("Hemataku/camera/a.jpg")).getOrThrow()
        File(requireNotNull(pending.uri.path)).writeText("data")

        val stored = pending.commit().getOrThrow()

        val finalFile = File(context.cacheDir, "Hemataku/camera/a.jpg")
        assertTrue(finalFile.exists())
        assertEquals(4L, stored.sizeBytes)
        assertEquals("a.jpg", stored.path.fileName)
        assertEquals(Uri.fromFile(finalFile), stored.uri)
        assertFalse(File(requireNotNull(pending.uri.path)).exists())
    }

    @Test
    fun abortRemovesThePendingFile() {
        val pending = storage.createPending(target("Hemataku/camera/b.jpg")).getOrThrow()
        val partFile = File(requireNotNull(pending.uri.path))
        assertTrue(partFile.exists())

        pending.abort()

        assertFalse(partFile.exists())
        assertFalse(File(context.cacheDir, "Hemataku/camera/b.jpg").exists())
    }

    @Test
    fun commitReplacesAnExistingFile() {
        val first = storage.createPending(target("c.jpg")).getOrThrow()
        File(requireNotNull(first.uri.path)).writeText("old")
        first.commit().getOrThrow()

        val second = storage.createPending(target("c.jpg")).getOrThrow()
        File(requireNotNull(second.uri.path)).writeText("newer")
        val stored = second.commit().getOrThrow()

        assertEquals(5L, stored.sizeBytes)
    }

    @Test
    fun filesLocationWritesUnderFilesDir() {
        val pending = storage.createPending(target("d.jpg", StorageLocation.Private.Files)).getOrThrow()

        val stored = pending.commit().getOrThrow()

        assertEquals(Uri.fromFile(File(context.filesDir, "d.jpg")), stored.uri)
    }

    @Test
    fun commitAfterAbortFails() {
        val pending = storage.createPending(target("e.jpg")).getOrThrow()
        pending.abort()

        val result = pending.commit()

        assertEquals(StorageResult.Failure(StorageError.NotFound), result)
    }

    @Test
    fun listReturnsCommittedFilesAndSkipsPendingOnes() {
        storage.createPending(target("Hemataku/receipts/a.jpg", StorageLocation.Private.Files)).getOrThrow().commit()
        storage.createPending(target("Hemataku/receipts/b.jpg", StorageLocation.Private.Files)).getOrThrow()

        val listed = storage.list(
            StorageLocation.Private.Files,
            StoragePath.of("Hemataku/receipts").getOrThrow(),
        ).getOrThrow()

        assertEquals(listOf("Hemataku/receipts/a.jpg"), listed.map { it.value })
    }

    @Test
    fun listOfAMissingDirectoryIsEmpty() {
        val listed = storage.list(
            StorageLocation.Private.Files,
            StoragePath.of("Hemataku/missing").getOrThrow(),
        ).getOrThrow()

        assertTrue(listed.isEmpty())
    }

    @Test
    fun deleteRemovesTheFileAndIsIdempotent() {
        val path = StoragePath.of("Hemataku/receipts/x.jpg").getOrThrow()
        storage.createPending(target(path.value, StorageLocation.Private.Files)).getOrThrow().commit()

        assertEquals(StorageResult.Success(Unit), storage.delete(StorageLocation.Private.Files, path))
        assertEquals(StorageResult.Success(Unit), storage.delete(StorageLocation.Private.Files, path))
        assertFalse(File(context.filesDir, path.value).exists())
    }

    @Test
    fun uriOfResolvesAnExistingFileAndFailsForAMissingOne() {
        val path = StoragePath.of("y.jpg").getOrThrow()
        assertEquals(
            StorageResult.Failure(StorageError.NotFound),
            storage.uriOf(StorageLocation.Private.Files, path),
        )
        storage.createPending(target(path.value, StorageLocation.Private.Files)).getOrThrow().commit()

        assertEquals(
            Uri.fromFile(File(context.filesDir, "y.jpg")),
            storage.uriOf(StorageLocation.Private.Files, path).getOrThrow(),
        )
    }

    @Test
    fun pathsThatEscapeTheRootAreRejected() {
        listOf("", " ", "/abs", "a/../b", "a//b", "a\\b", "./a").forEach { raw ->
            assertEquals(
                raw,
                StorageResult.Failure(StorageError.InvalidPath),
                StoragePath.of(raw),
            )
        }
    }
}
