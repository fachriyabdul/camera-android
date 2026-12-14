package id.fichy.core.camera.receipt

// Thresholds are tuned for the engine's analysis frames (long edge 240 px).
object ReceiptDetectionConfig {
    const val MIN_AREA_FRACTION = 0.25f
    const val MIN_CONTRAST = 40
    const val MIN_FILL_RATIO = 0.6f
    const val MIN_ASPECT = 1.1f
    const val MAX_ASPECT = 6f
    const val BORDER_MARGIN = 0.015f
    const val MAX_TOUCHED_SIDES = 2
    const val STABLE_MILLIS = 700L
    const val LOST_GRACE_MILLIS = 400L
    const val STABLE_CORNER_DISTANCE = 0.04f
    const val SMOOTHING_WEIGHT = 0.5f
    const val NO_DETECTION_HINT_MILLIS = 8_000L
}
