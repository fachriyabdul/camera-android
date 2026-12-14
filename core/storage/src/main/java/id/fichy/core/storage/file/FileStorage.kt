package id.fichy.core.storage.file

import android.net.Uri
import id.fichy.core.storage.file.model.FileTarget
import id.fichy.core.storage.file.model.StorageLocation
import id.fichy.core.storage.file.model.StoragePath
import id.fichy.core.storage.file.model.StoredFile
import id.fichy.core.storage.file.result.StorageResult

interface PendingFile {
    val uri: Uri

    fun commit(): StorageResult<StoredFile>

    fun abort()
}

interface FileStorage {
    fun createPending(target: FileTarget): StorageResult<PendingFile>

    fun uriOf(location: StorageLocation, path: StoragePath): StorageResult<Uri>

    fun list(location: StorageLocation, directory: StoragePath): StorageResult<List<StoragePath>>

    fun delete(location: StorageLocation, path: StoragePath): StorageResult<Unit>
}
