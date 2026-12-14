package id.fichy.camera.core.api.result

sealed interface CameraResult<out T> {

    data class Success<T>(
        val data: T,
    ) : CameraResult<T>

    data class Failure(
        val error: CameraError,
    ) : CameraResult<Nothing>
}
