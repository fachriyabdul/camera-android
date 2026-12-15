package id.fichy.camera.core.sizing

import android.hardware.camera2.params.StreamConfigurationMap
import android.media.MediaRecorder
import android.util.Size
import id.fichy.camera.core.api.config.CameraResolutionPreference
import kotlin.math.abs

internal object VideoSizeSelector {
    fun select(
        map: StreamConfigurationMap,
        preferredAspect: Float,
        preference: CameraResolutionPreference = CameraResolutionPreference.Auto,
    ): Size? = runCatching {
        val vids = map.getOutputSizes(MediaRecorder::class.java)
        if (preference != CameraResolutionPreference.Auto) {
            return@runCatching OutputSizeSelector.select(vids.toList(), preferredAspect, preference)
        }
        val byAspectThenArea = compareBy<Size>({ abs(outputAspectRatio(it) - preferredAspect) })
            .thenByDescending { it.width * it.height }
        vids.filter { it.width * it.height <= 1920 * 1080 }.sortedWith(byAspectThenArea).firstOrNull()
            ?: vids.minWith(byAspectThenArea)
    }.getOrNull()
}
