package id.fichy.camera.samples

import android.content.Context
import id.fichy.camera.document.ml.OnnxDocumentQuadDetector

private const val MODEL_ASSET = "document/corner_model.onnx"

internal fun loadMlDetector(context: Context): OnnxDocumentQuadDetector? =
    runCatching {
        context.assets.open(MODEL_ASSET).use { OnnxDocumentQuadDetector(it.readBytes()) }
    }.getOrNull()
