package id.fichy.camera.core.camera2.session

internal object Camera2SurfaceTargets {

    fun <T> previewSessionOutputs(preview: T, analysis: T? = null, still: T? = null): List<T> =
        listOfNotNull(preview, analysis, still)

    fun <T> previewRepeatingTargets(preview: T, analysis: T? = null): List<T> =
        listOfNotNull(preview, analysis)

    fun <T> photoSessionOutputs(
        preview: T,
        still: T,
    ): List<T> = listOf(preview, still)

    fun <T> stillCaptureTargets(still: T): List<T> =
        listOf(still)

    fun <T> recordingSessionOutputs(
        preview: T,
        recorder: T,
    ): List<T> = listOf(preview, recorder)
}
