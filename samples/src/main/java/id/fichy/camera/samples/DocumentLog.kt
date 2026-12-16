package id.fichy.camera.samples

import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.mutableStateListOf
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.quality.DocumentQualityConfig

internal class DocumentLog(private val modelLoaded: Boolean) {
    private val entries = mutableStateListOf<String>()
    private val startedAt = SystemClock.elapsedRealtime()
    private var frames = 0L
    private var totalMillis = 0L
    private var maxMillis = 0L
    private var lastKey: String? = null

    val size: Int
        get() = entries.size

    fun add(text: String) {
        val seconds = (SystemClock.elapsedRealtime() - startedAt) / MILLIS_PER_SECOND
        entries.add("%7.2fs %s".format(seconds, text))
        if (entries.size > MAX_ENTRIES) entries.removeAt(0)
    }

    fun noteScan(scan: ScanSnapshot) {
        frames++
        totalMillis += scan.millis
        maxMillis = maxOf(maxMillis, scan.millis)
        val key = "${scan.lock.name()} ${scan.gate ?: "-"}"
        if (key == lastKey) return
        lastKey = key
        add("$key tajam=${scan.sharpness.sharpnessText()} frame=${scan.frameWidth}x${scan.frameHeight} ${scan.millis}ms")
    }

    fun clear() {
        entries.clear()
        frames = 0L
        totalMillis = 0L
        maxMillis = 0L
        lastKey = null
    }

    fun text(): String {
        val average = if (frames == 0L) 0f else totalMillis.toFloat() / frames
        return buildString {
            appendLine("FichyCamera log dokumen")
            appendLine("Perangkat: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Model deteksi: ${if (modelLoaded) "ada" else "tidak ada"}")
            appendLine(
                "Ambang: preview=${DocumentQualityConfig.MIN_PREVIEW_SHARPNESS} foto=${DocumentQualityConfig.MIN_PHOTO_SHARPNESS} " +
                    "relatif=${DocumentQualityConfig.MIN_SHARE_OF_BEST} gerak=${DocumentQualityConfig.MAX_CORNER_SPEED}/s " +
                    "gelap<${DocumentQualityConfig.MIN_MEAN_LUMA} silau>=${DocumentQualityConfig.CLIPPED_LUMA}x${DocumentQualityConfig.MAX_CLIPPED_SHARE} " +
                    "siap=${DocumentQualityConfig.READY_FRAMES} timeout=${DocumentQualityConfig.GATE_TIMEOUT_MILLIS}ms",
            )
            appendLine("Frame: $frames, rata-rata %.1f ms, maks $maxMillis ms".format(average))
            appendLine("---")
            entries.forEach { appendLine(it) }
        }
    }

    private fun DocumentLock.name(): String = when (this) {
        DocumentLock.Searching -> "Mencari"
        is DocumentLock.Tracking -> "Melacak"
        is DocumentLock.Locked -> "Terkunci"
    }

    private companion object {
        const val MAX_ENTRIES = 300
        const val MILLIS_PER_SECOND = 1000f
    }
}
