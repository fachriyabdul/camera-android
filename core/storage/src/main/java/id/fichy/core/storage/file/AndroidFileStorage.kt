package id.fichy.core.storage.file

import android.content.Context
import android.net.Uri
import id.fichy.core.storage.file.model.FileTarget
import id.fichy.core.storage.file.model.StorageLocation
import id.fichy.core.storage.file.model.StoragePath
import id.fichy.core.storage.file.model.StoredFile
import id.fichy.core.storage.file.result.StorageError
import id.fichy.core.storage.file.result.StorageResult
import id.fichy.core.storage.file.result.getOrNull
import java.io.File
import java.io.IOException

class AndroidFileStorage(private val context: Context) : FileStorage {

    private fun rootOf(location: StorageLocation): File = when (location) {
        StorageLocation.Private.Cache -> context.cacheDir
        StorageLocation.Private.Files -> context.filesDir
    }

    private inline fun <T> guarded(block: () -> StorageResult<T>): StorageResult<T> = try {
        block()
    } catch (error: SecurityException) {
        StorageResult.Failure(StorageError.PermissionDenied)
    } catch (error: IOException) {
        StorageResult.Failure(StorageError.Io(error))
    }

    override fun uriOf(location: StorageLocation, path: StoragePath): StorageResult<Uri> = guarded {
        val file = File(rootOf(location), path.value)
        if (file.isFile) StorageResult.Success(Uri.fromFile(file)) else StorageResult.Failure(StorageError.NotFound)
    }

    override fun list(location: StorageLocation, directory: StoragePath): StorageResult<List<StoragePath>> = guarded {
        val files = File(rootOf(location), directory.value).listFiles().orEmpty()
        val paths = files
            .filter { it.isFile && !it.name.endsWith(PART_SUFFIX) }
            .mapNotNull { StoragePath.of("${directory.value}/${it.name}").getOrNull() }
        StorageResult.Success(paths)
    }

    override fun delete(location: StorageLocation, path: StoragePath): StorageResult<Unit> = guarded {
        val file = File(rootOf(location), path.value)
        if (file.exists() && !file.delete()) throw IOException("Cannot delete ${file.name}")
        StorageResult.Success(Unit)
    }

    override fun createPending(target: FileTarget): StorageResult<PendingFile> = try {
        val root = rootOf(target.location)
        val finalFile = File(root, target.path.value)
        val parent = finalFile.parentFile ?: root
        if (!parent.isDirectory && !parent.mkdirs()) {
            throw IOException("Cannot create directory ${parent.name}")
        }
        val partFile = File(parent, finalFile.name + PART_SUFFIX)
        if (!partFile.exists() && !partFile.createNewFile()) {
            throw IOException("Cannot create file ${partFile.name}")
        }
        StorageResult.Success(AndroidPendingFile(partFile, finalFile, target.path))
    } catch (error: SecurityException) {
        StorageResult.Failure(StorageError.PermissionDenied)
    } catch (error: IOException) {
        StorageResult.Failure(StorageError.Io(error))
    }

    private class AndroidPendingFile(
        private val partFile: File,
        private val finalFile: File,
        private val path: StoragePath,
    ) : PendingFile {

        private var finished = false

        override val uri: Uri = Uri.fromFile(partFile)

        override fun commit(): StorageResult<StoredFile> {
            if (finished) return StorageResult.Failure(StorageError.NotFound)
            return try {
                if (!partFile.exists()) return StorageResult.Failure(StorageError.NotFound)
                if (finalFile.exists() && !finalFile.delete()) {
                    throw IOException("Cannot replace ${finalFile.name}")
                }
                if (!partFile.renameTo(finalFile)) {
                    throw IOException("Cannot move ${partFile.name}")
                }
                finished = true
                StorageResult.Success(StoredFile(Uri.fromFile(finalFile), path, finalFile.length()))
            } catch (error: SecurityException) {
                StorageResult.Failure(StorageError.PermissionDenied)
            } catch (error: IOException) {
                StorageResult.Failure(StorageError.Io(error))
            }
        }

        override fun abort() {
            if (finished) return
            finished = true
            partFile.delete()
        }
    }

    private companion object {
        const val PART_SUFFIX = ".part"
    }
}
