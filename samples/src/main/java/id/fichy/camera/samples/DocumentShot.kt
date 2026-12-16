package id.fichy.camera.samples

import android.graphics.Bitmap
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.document.quality.DocumentPhotoQuality
import java.io.File

internal class DocumentShot(
    val media: CapturedMedia,
    val bitmap: Bitmap,
    val quality: DocumentPhotoQuality,
) {
    fun summary(retried: Boolean): String {
        val parts = mutableListOf("Foto ${media.sizeBytes} B", "tajam ${quality.sharpness.sharpnessText()}")
        if (retried) parts.add("diulang")
        if (!quality.isAcceptable) parts.add("Peringatan: ${quality.issues.joinToString { it.label() }}")
        return parts.joinToString(" | ")
    }

    fun logLine(): String =
        "ukuran=${media.sizeBytes}B dim=${bitmap.width}x${bitmap.height} tajam=${quality.sharpness.sharpnessText()} " +
            "luma=%.1f silau=%.2f masalah=${quality.issues.map { it.name }}".format(quality.meanLuma, quality.clippedShare)

    fun discard() {
        media.uri.path?.let { File(it).delete() }
        bitmap.recycle()
    }

    fun beats(other: DocumentShot): Boolean {
        val mine = quality.issues.size
        val theirs = other.quality.issues.size
        if (mine != theirs) return mine < theirs
        return (quality.sharpness ?: -1f) > (other.quality.sharpness ?: -1f)
    }
}

internal fun keepBetter(first: DocumentShot, second: DocumentShot): DocumentShot {
    val winner = if (second.beats(first)) second else first
    val loser = if (winner === first) second else first
    loser.discard()
    return winner
}
