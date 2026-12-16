package id.fichy.camera.core.camera2.session

internal data class PreviewSessionShape(val analysis: Boolean, val still: Boolean)

internal fun previewSessionShapes(hasAnalysis: Boolean, hasStill: Boolean): List<PreviewSessionShape> =
    listOf(
        PreviewSessionShape(analysis = hasAnalysis, still = hasStill),
        PreviewSessionShape(analysis = hasAnalysis, still = false),
        PreviewSessionShape(analysis = false, still = false),
    ).distinct()
