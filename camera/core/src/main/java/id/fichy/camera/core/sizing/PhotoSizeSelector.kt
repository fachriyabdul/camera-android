package id.fichy.camera.core.sizing

import android.graphics.ImageFormat
import android.hardware.camera2.params.StreamConfigurationMap
import android.util.Size
import id.fichy.camera.core.api.config.CameraResolutionPreference
import kotlin.math.abs

internal object PhotoSizeSelector {
    fun select(
        map: StreamConfigurationMap,
        preferredAspect: Float,
        preference: CameraResolutionPreference = CameraResolutionPreference.Auto,
    ): Size {
        val jpg = map.getOutputSizes(ImageFormat.JPEG) ?: return Size(1280, 960)
        if (preference != CameraResolutionPreference.Auto) {
            return OutputSizeSelector.select(jpg.toList(), preferredAspect, preference)
        }
        val same = jpg.filter { abs(outputAspectRatio(it) - preferredAspect) <= OUTPUT_ASPECT_TOLERANCE }
        return same.maxByOrNull { it.width.toLong() * it.height.toLong() }
            ?: jpg.minWith(
                compareBy<Size>({ abs(outputAspectRatio(it) - preferredAspect) })
                    .thenByDescending { it.width * it.height },
            )
    }
}
