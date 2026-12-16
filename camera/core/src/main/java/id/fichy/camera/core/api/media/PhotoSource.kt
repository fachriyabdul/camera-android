package id.fichy.camera.core.api.media

sealed interface PhotoSource {

    data object FullProcessing : PhotoSource

    data class StreamFrame(
        val timestampMillis: Long? = null,
    ) : PhotoSource
}
