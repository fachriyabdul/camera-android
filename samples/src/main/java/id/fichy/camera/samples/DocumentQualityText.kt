package id.fichy.camera.samples

import id.fichy.camera.document.quality.DocumentQualityIssue
import id.fichy.camera.document.quality.QualityGateState

internal fun DocumentQualityIssue.label(): String = when (this) {
    DocumentQualityIssue.TooDark -> "Terlalu gelap"
    DocumentQualityIssue.TooBright -> "Terlalu silau"
    DocumentQualityIssue.Moving -> "Tahan, HP masih bergerak"
    DocumentQualityIssue.Blurry -> "Gambar belum tajam"
    DocumentQualityIssue.TooSmall -> "Struk terlalu kecil di foto"
}

internal fun QualityGateState?.hint(): String? = when (this) {
    is QualityGateState.Waiting -> issue?.label()
    QualityGateState.Ready -> "Siap"
    QualityGateState.TimedOut -> "Waktu habis, tetap memotret"
    null -> null
}

internal fun Float?.sharpnessText(): String = this?.let { "%.3f".format(it) } ?: "-"
