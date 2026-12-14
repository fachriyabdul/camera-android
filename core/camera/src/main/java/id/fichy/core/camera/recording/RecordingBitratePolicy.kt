package id.fichy.core.camera.recording

import android.util.Size

internal object RecordingBitratePolicy {
    fun calculateRecommendedBitrate(res: Size, fps: Int): Int {
        return calculateRecommendedBitrate(width = res.width, height = res.height, fps = fps)
    }

    fun calculateRecommendedBitrate(width: Int, height: Int, fps: Int): Int {
        val px = width.toLong() * height.toLong()
        val base = when {
            px >= 3840L * 2160L -> 12_000_000
            px >= 2560L * 1440L -> 9_000_000
            px >= 1920L * 1080L -> 6_000_000
            px >= 1280L * 720L -> 3_500_000
            else -> 2_000_000
        }
        val mult = when {
            fps <= 24 -> 0.85
            fps <= 30 -> 1.0
            fps <= 60 -> 1.5
            fps <= 90 -> 1.75
            fps <= 120 -> 2.0
            else -> 2.5
        }
        return (base * mult).toInt().coerceIn(2_000_000, 100_000_000)
    }
}
