package id.fichy.camera.core.camera2.session

private const val CALIBRATED_LONG_EDGE = 1280

internal fun sharpnessScaleFactor(longEdge: Int): Int =
    maxOf(1, (longEdge + CALIBRATED_LONG_EDGE / 2) / CALIBRATED_LONG_EDGE)
