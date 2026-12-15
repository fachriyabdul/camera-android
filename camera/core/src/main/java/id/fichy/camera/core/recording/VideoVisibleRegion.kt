package id.fichy.camera.core.recording

import id.fichy.camera.core.api.media.NormalizedRect

internal object VideoVisibleRegion {

    fun compute(
        videoWidth: Int,
        videoHeight: Int,
        rotationDegrees: Int,
        viewAspect: Float?,
        targetAspect: Float?,
        turned: Boolean = false,
    ): NormalizedRect? {
        if (videoWidth <= 0 || videoHeight <= 0) return null
        if (viewAspect != null && viewAspect <= 0f) return null
        if (targetAspect != null && targetAspect <= 0f) return null
        val rotated = rotationDegrees % 180 != 0
        val frameWidth = (if (rotated) videoHeight else videoWidth).toFloat()
        val frameHeight = (if (rotated) videoWidth else videoHeight).toFloat()

        var width = frameWidth
        var height = frameHeight
        if (viewAspect != null) {
            val fitted = fit(width, height, if (turned) 1f / viewAspect else viewAspect)
            width = fitted.first
            height = fitted.second
        }
        if (targetAspect != null) {
            val fitted = fit(width, height, if (turned) 1f / targetAspect else targetAspect)
            width = fitted.first
            height = fitted.second
        }

        val widthFraction = width / frameWidth
        val heightFraction = height / frameHeight
        if (widthFraction >= FULL && heightFraction >= FULL) return null
        return NormalizedRect(
            left = (1f - widthFraction) / 2f,
            top = (1f - heightFraction) / 2f,
            right = (1f + widthFraction) / 2f,
            bottom = (1f + heightFraction) / 2f,
        )
    }

    private fun fit(width: Float, height: Float, aspect: Float): Pair<Float, Float> =
        if (width / height > aspect) height * aspect to height else width to width / aspect

    private const val FULL = 0.995f
}
