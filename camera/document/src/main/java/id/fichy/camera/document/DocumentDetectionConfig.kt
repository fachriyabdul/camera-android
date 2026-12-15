package id.fichy.camera.document

object DocumentDetectionConfig {
    const val STABLE_MILLIS = 700L
    const val LOST_GRACE_MILLIS = 400L
    const val STABLE_CORNER_DISTANCE = 0.04f
    const val SMOOTHING_WEIGHT = 0.5f
    const val NO_DETECTION_HINT_MILLIS = 8_000L
}
