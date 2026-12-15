package id.fichy.camera.document

object DocumentDetectionConfig {
    const val MIN_AREA_FRACTION = 0.08f
    const val MIN_CONTRAST = 40
    const val MIN_FILL_RATIO = 0.6f
    const val MIN_ASPECT = 1.0f
    const val MAX_ASPECT = 6f
    const val BORDER_MARGIN = 0.015f
    const val MAX_TOUCHED_SIDES = 2
    const val MIN_SIDE_RATIO = 0.5f
    const val OPEN_RADIUS = 2
    const val THRESHOLD_STEP = 12
    const val THRESHOLD_LEVELS = 4
    const val RING_MARGIN_FRACTION = 0.04f
    const val STABLE_MILLIS = 700L
    const val LOST_GRACE_MILLIS = 400L
    const val STABLE_CORNER_DISTANCE = 0.04f
    const val SMOOTHING_WEIGHT = 0.5f
    const val NO_DETECTION_HINT_MILLIS = 8_000L
}

