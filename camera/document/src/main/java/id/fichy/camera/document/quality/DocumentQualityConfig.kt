package id.fichy.camera.document.quality

object DocumentQualityConfig {
    const val MIN_PREVIEW_SHARPNESS = 0.05f
    const val MIN_PHOTO_SHARPNESS = 0.05f
    const val MIN_SHARE_OF_BEST = 0.7f
    const val MAX_CORNER_SPEED = 0.10f
    const val MIN_MEAN_LUMA = 50f
    const val CLIPPED_LUMA = 253
    const val MAX_CLIPPED_SHARE = 0.35f
    const val READY_FRAMES = 2
    const val GATE_TIMEOUT_MILLIS = 2_000L
    const val INSPECTION_LONG_EDGE = 1568
    const val MIN_SHORT_EDGE = 360
}
