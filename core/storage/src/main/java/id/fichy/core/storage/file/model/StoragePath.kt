package id.fichy.core.storage.file.model

import id.fichy.core.storage.file.result.StorageError
import id.fichy.core.storage.file.result.StorageResult

@JvmInline
value class StoragePath private constructor(val value: String) {

    val fileName: String get() = value.substringAfterLast('/')

    companion object {
        const val APP_DIRECTORY = "Hemataku"

        fun of(raw: String): StorageResult<StoragePath> {
            val segments = raw.split('/')
            val valid = raw.isNotBlank() &&
                !raw.startsWith('/') &&
                '\\' !in raw &&
                segments.none { it.isBlank() || it == "." || it == ".." }
            return if (valid) {
                StorageResult.Success(StoragePath(raw))
            } else {
                StorageResult.Failure(StorageError.InvalidPath)
            }
        }
    }
}
