package id.fichy.camera.core.sizing
import id.fichy.camera.core.camera2.device.hardwareLevel
import id.fichy.camera.core.camera2.device.isFrontFacing
import id.fichy.camera.core.api.config.CameraResolutionCapabilities
import id.fichy.camera.core.api.config.CameraResolutionOption
import id.fichy.camera.core.api.config.CameraResolutionPreference
import id.fichy.camera.core.api.config.CameraResolutionPreset
import id.fichy.camera.core.api.config.CameraResolutionSize
import id.fichy.camera.core.preview.TexturePreviewLayoutCalculator

import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.MediaRecorder
import android.util.Size
import android.view.Surface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal object CameraStreamSizeSelector {
    data class CameraSizeCandidate(
        val width: Int,
        val height: Int,
    ) {
        val area: Long = width.toLong() * height.toLong()
    }

    fun selectPreviewSize(
        map: StreamConfigurationMap,
        chars: CameraCharacteristics,
        targetAspect: Float,
        displayRotation: Int = Surface.ROTATION_0,
    ): Size {
        val choices = map.getOutputSizes(android.graphics.SurfaceTexture::class.java) ?: return Size(1280, 720)
        val level = chars.hardwareLevel()
        val isFront = chars.isFrontFacing()
        val sensorOrientationDegrees = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val selected = selectPreviewSize(
            choices = choices.map { it.toCandidate() },
            hardwareLevel = level,
            isFront = isFront,
            sensorOrientationDegrees = sensorOrientationDegrees,
            targetAspect = targetAspect,
            displayRotation = displayRotation,
        )
        return choices.firstOrNull { it.width == selected.width && it.height == selected.height }
            ?: Size(selected.width, selected.height)
    }

    fun selectPreviewSize(
        choices: List<CameraSizeCandidate>,
        hardwareLevel: Int,
        isFront: Boolean,
        sensorOrientationDegrees: Int,
        targetAspect: Float,
        displayRotation: Int = Surface.ROTATION_0,
    ): CameraSizeCandidate {
        val maxArea = when {
            hardwareLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> 1920 * 1080
            isFront -> 1280 * 720
            else -> 1920 * 1080
        }
        fun previewAspectDelta(size: CameraSizeCandidate): Float =
            abs(previewDisplayAspectRatio(size, sensorOrientationDegrees, displayRotation) - targetAspect)

        return choices.filter { it.area <= maxArea }
            .sortedWith(
                compareBy<CameraSizeCandidate>({ previewAspectDelta(it) })
                    .thenByDescending { it.area },
            )
            .firstOrNull()
            ?: choices.minWith(
                compareBy<CameraSizeCandidate>({ previewAspectDelta(it) })
                    .thenByDescending { it.area },
            )
    }

    fun previewDisplayAspectRatio(
        size: Size,
        sensorOrientationDegrees: Int,
        displayRotation: Int = Surface.ROTATION_0,
    ): Float = previewDisplayAspectRatio(size.toCandidate(), sensorOrientationDegrees, displayRotation)

    fun previewDisplayAspectRatio(
        size: CameraSizeCandidate,
        sensorOrientationDegrees: Int,
        displayRotation: Int = Surface.ROTATION_0,
    ): Float {
        val bufferDimensions = TexturePreviewLayoutCalculator.bufferDimensions(
            previewWidth = size.width,
            previewHeight = size.height,
            displayRotation = displayRotation,
            sensorOrientationDegrees = sensorOrientationDegrees,
        )
        return bufferDimensions.width.toFloat() / bufferDimensions.height.toFloat()
    }

    fun outputAspectRatio(size: Size): Float =
        outputAspectRatio(size.toCandidate())

    fun outputAspectRatio(size: CameraSizeCandidate): Float =
        max(size.width, size.height).toFloat() / min(size.width, size.height).toFloat()

    fun selectPhotoSize(map: StreamConfigurationMap, preferredAspect: Float): Size {
        return selectPhotoSize(
            map = map,
            preferredAspect = preferredAspect,
            preference = CameraResolutionPreference.Auto,
        )
    }

    fun selectPhotoSize(
        map: StreamConfigurationMap,
        preferredAspect: Float,
        preference: CameraResolutionPreference,
    ): Size {
        val jpg = map.getOutputSizes(android.graphics.ImageFormat.JPEG) ?: return Size(1280, 960)
        if (preference != CameraResolutionPreference.Auto) {
            return selectOutputSize(jpg.toList(), preferredAspect, preference)
        }
        val same = jpg.filter { abs(outputAspectRatio(it) - preferredAspect) <= 0.03f }
        return same.maxByOrNull { it.width.toLong() * it.height.toLong() }
            ?: jpg.minWith(
                compareBy<Size>({ abs(outputAspectRatio(it) - preferredAspect) })
                    .thenByDescending { it.width * it.height },
            )
    }

    fun selectAnalysisSize(map: StreamConfigurationMap, previewSize: Size, targetLongEdge: Int): Size? {
        val choices = map.getOutputSizes(ImageFormat.YUV_420_888)?.toList().orEmpty()
        if (choices.isEmpty()) return null
        val selected = selectAnalysisCandidate(
            choices = choices.map { it.toCandidate() },
            previewAspect = outputAspectRatio(previewSize),
            targetLongEdge = targetLongEdge,
        )
        return choices.firstOrNull { it.width == selected.width && it.height == selected.height }
    }

    fun selectAnalysisCandidate(
        choices: List<CameraSizeCandidate>,
        previewAspect: Float,
        targetLongEdge: Int = MIN_ANALYSIS_SOURCE_LONG_EDGE,
    ): CameraSizeCandidate {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val matching = choices.filter { abs(outputAspectRatio(it) - previewAspect) <= OUTPUT_ASPECT_TOLERANCE }
        val pool = matching.ifEmpty {
            val closest = choices.minOf { abs(outputAspectRatio(it) - previewAspect) }
            choices.filter { abs(outputAspectRatio(it) - previewAspect) == closest }
        }
        val neededLongEdge = max(MIN_ANALYSIS_SOURCE_LONG_EDGE, targetLongEdge)
        val enough = pool.filter { max(it.width, it.height) >= neededLongEdge }
        return enough.minByOrNull { it.area } ?: pool.maxBy { it.area }
    }

    fun selectVideoSize(
        map: StreamConfigurationMap,
        preferredAspect: Float,
    ): Size? = selectVideoSize(
        map = map,
        preferredAspect = preferredAspect,
        preference = CameraResolutionPreference.Auto,
    )

    fun selectVideoSize(
        map: StreamConfigurationMap,
        preferredAspect: Float,
        preference: CameraResolutionPreference,
    ): Size? = runCatching {
        val vids = map.getOutputSizes(MediaRecorder::class.java)
        if (preference != CameraResolutionPreference.Auto) {
            return@runCatching selectOutputSize(vids.toList(), preferredAspect, preference)
        }
        vids.filter { it.width * it.height <= 1920 * 1080 }
            .sortedWith(
                compareBy<Size>({ abs(outputAspectRatio(it) - preferredAspect) })
                    .thenByDescending { it.width * it.height },
            )
            .firstOrNull()
            ?: vids.minWith(
                compareBy<Size>({ abs(outputAspectRatio(it) - preferredAspect) })
                    .thenByDescending { it.width * it.height },
            )
    }.getOrNull()

    fun selectOutputSize(
        choices: List<Size>,
        preferredAspect: Float,
        preference: CameraResolutionPreference,
    ): Size {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val selected = selectOutputCandidate(
            choices = choices.map { it.toCandidate() },
            preferredAspect = preferredAspect,
            preference = preference,
        )
        return choices.firstOrNull { it.width == selected.width && it.height == selected.height }
            ?: Size(selected.width, selected.height)
    }

    fun selectOutputCandidate(
        choices: List<CameraSizeCandidate>,
        preferredAspect: Float,
        preference: CameraResolutionPreference,
    ): CameraSizeCandidate {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val candidates = aspectMatchingOrAll(choices, preferredAspect)
        return when (preference) {
            CameraResolutionPreference.Auto -> candidates.sortedWith(outputQualityComparator(preferredAspect)).first()
            CameraResolutionPreference.Lowest -> candidates.minWith(
                compareBy<CameraSizeCandidate>({ it.area })
                    .thenBy { abs(outputAspectRatio(it) - preferredAspect) },
            )

            CameraResolutionPreference.Highest -> candidates.minWith(
                compareByDescending<CameraSizeCandidate> { it.area }
                    .thenBy { abs(outputAspectRatio(it) - preferredAspect) },
            )

            is CameraResolutionPreference.Preset -> candidates.minWith(
                compareBy<CameraSizeCandidate>({ abs(min(it.width, it.height) - preference.preset.shortEdge) })
                    .thenBy { abs(outputAspectRatio(it) - preferredAspect) }
                    .thenByDescending { it.area },
            )
        }
    }

    fun resolutionOptions(
        choices: List<Size>,
        preferredAspect: Float,
    ): List<CameraResolutionOption> =
        resolutionOptionsForCandidates(
            choices = choices.map { it.toCandidate() },
            preferredAspect = preferredAspect,
        )

    fun resolutionOptionsForCandidates(
        choices: List<CameraSizeCandidate>,
        preferredAspect: Float,
    ): List<CameraResolutionOption> {
        if (choices.isEmpty()) return emptyList()
        val candidates = aspectMatchingOrAll(choices, preferredAspect)
        val options = mutableListOf<CameraResolutionOption>()

        options += CameraResolutionOption(
            preference = CameraResolutionPreference.Lowest,
            size = selectOutputCandidate(candidates, preferredAspect, CameraResolutionPreference.Lowest).toResolutionSize(),
        )

        CameraResolutionPreset.entries.forEach { preset ->
            candidates
                .filter { min(it.width, it.height) == preset.shortEdge }
                .maxByOrNull { it.width.toLong() * it.height.toLong() }
                ?.let { size ->
                    options += CameraResolutionOption(
                        preference = CameraResolutionPreference.Preset(preset),
                        size = size.toResolutionSize(),
                    )
                }
        }

        options += CameraResolutionOption(
            preference = CameraResolutionPreference.Highest,
            size = selectOutputCandidate(candidates, preferredAspect, CameraResolutionPreference.Highest).toResolutionSize(),
        )

        return options
    }

    fun resolutionCapabilities(
        map: StreamConfigurationMap,
        photoAspect: Float,
        videoAspect: Float,
    ): CameraResolutionCapabilities {
        val photoChoices = map.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
        val videoChoices = runCatching {
            map.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
        }.getOrDefault(emptyList())
        return CameraResolutionCapabilities(
            photoOptions = resolutionOptions(photoChoices, photoAspect),
            videoOptions = resolutionOptions(videoChoices, videoAspect),
        )
    }

    private fun aspectMatchingOrAll(
        choices: List<CameraSizeCandidate>,
        preferredAspect: Float,
    ): List<CameraSizeCandidate> =
        choices.filter { abs(outputAspectRatio(it) - preferredAspect) <= OUTPUT_ASPECT_TOLERANCE }
            .ifEmpty { choices }

    private fun outputQualityComparator(preferredAspect: Float): Comparator<CameraSizeCandidate> =
        compareBy<CameraSizeCandidate>({ abs(outputAspectRatio(it) - preferredAspect) })
            .thenByDescending { it.area }

    private fun CameraSizeCandidate.toResolutionSize(): CameraResolutionSize =
        CameraResolutionSize(width = width, height = height)

    private fun Size.toCandidate(): CameraSizeCandidate =
        CameraSizeCandidate(width = width, height = height)

    private const val OUTPUT_ASPECT_TOLERANCE = 0.03f
    private const val MIN_ANALYSIS_SOURCE_LONG_EDGE = 640
}
