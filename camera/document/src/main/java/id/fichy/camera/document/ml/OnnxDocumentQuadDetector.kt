package id.fichy.camera.document.ml

import android.graphics.Bitmap
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedQuad
import java.io.Closeable

class OnnxDocumentQuadDetector(
    modelBytes: ByteArray,
    private val heatmapThreshold: Float = DocumentMlConfig.HEATMAP_THRESHOLD,
    private val minPeak: Float = DocumentMlConfig.MIN_PEAK,
    private val minAreaFraction: Float = DocumentMlConfig.MIN_AREA_FRACTION,
) : Closeable {

    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession = environment.createSession(modelBytes, OrtSession.SessionOptions())
    private val inputName: String = session.inputNames.first()

    var lastRejection: MlRejection = MlRejection.None
        private set

    fun detect(bitmap: Bitmap): NormalizedQuad? = detect(frameOf(bitmap))

    fun detect(frame: LumaFrame): NormalizedQuad? {
        lastRejection = MlRejection.None
        val argb = frame.argb ?: return reject(MlRejection.NoRgbFrame)
        val size = DocumentMlConfig.INPUT_SIZE
        val maps = try {
            infer(bgrTensor(argb, frame.width, frame.height, size), size)
        } catch (_: Exception) {
            return reject(MlRejection.InferenceFailed)
        } ?: return reject(MlRejection.BadOutput)

        val (quad, rejection) = decodeQuad(maps, heatmapThreshold, minPeak)
        if (quad == null) return reject(rejection)
        if (!quad.isConvex) return reject(MlRejection.NotConvex)
        if (quad.area < minAreaFraction) return reject(MlRejection.TooSmall)
        return quad
    }

    override fun close() {
        session.close()
    }

    private fun infer(input: java.nio.FloatBuffer, size: Int): CornerHeatmaps? {
        OnnxTensor.createTensor(environment, input, longArrayOf(1, 3, size.toLong(), size.toLong())).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val output = result.get(0) as? OnnxTensor ?: return null
                val shape = output.info.shape
                if (shape.size != 4) return null
                val values = FloatArray(output.floatBuffer.remaining())
                output.floatBuffer.get(values)
                return CornerHeatmaps(shape[1].toInt(), shape[3].toInt(), shape[2].toInt(), values)
            }
        }
    }

    private fun reject(reason: MlRejection): NormalizedQuad? {
        lastRejection = reason
        return null
    }
}
