package id.fichy.core.storage.file.result

sealed interface StorageError {
    data object InvalidPath : StorageError
    data object PermissionDenied : StorageError
    data object NotFound : StorageError
    data class Io(val cause: Throwable) : StorageError
}

class StorageException(val error: StorageError) : Exception(
    when (error) {
        StorageError.InvalidPath -> "Invalid storage path"
        StorageError.PermissionDenied -> "Storage permission denied"
        StorageError.NotFound -> "Storage file not found"
        is StorageError.Io -> error.cause.message
    },
    (error as? StorageError.Io)?.cause,
)

sealed interface StorageResult<out T> {
    data class Success<out T>(val value: T) : StorageResult<T>
    data class Failure(val error: StorageError) : StorageResult<Nothing>
}

inline fun <T, R> StorageResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (StorageError) -> R,
): R = when (this) {
    is StorageResult.Success -> onSuccess(value)
    is StorageResult.Failure -> onFailure(error)
}

fun <T> StorageResult<T>.getOrNull(): T? = (this as? StorageResult.Success)?.value

fun <T> StorageResult<T>.getOrThrow(): T = when (this) {
    is StorageResult.Success -> value
    is StorageResult.Failure -> throw StorageException(error)
}
