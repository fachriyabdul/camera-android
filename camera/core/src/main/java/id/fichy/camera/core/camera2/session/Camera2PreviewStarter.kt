package id.fichy.camera.core.camera2.session

import android.Manifest
import android.hardware.camera2.CameraCharacteristics
import android.util.Size
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.api.config.FrameAnalysisConfig
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.sizing.CameraStreamSizeSelector
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.camera2.device.CameraLensResolver
import id.fichy.camera.core.camera2.device.CameraPermissionChecker
import id.fichy.camera.core.camera2.device.hardwareMaxZoomRatio
import id.fichy.camera.core.zoom.CameraZoomCalculator
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.sizing.CameraStreamSizeSelector.selectPhotoSize
import id.fichy.camera.core.sizing.CameraStreamSizeSelector.selectPreviewSize
import id.fichy.camera.core.sizing.CameraStreamSizeSelector.selectVideoSize
import id.fichy.camera.core.sizing.toOutputAspectRatio
import id.fichy.camera.core.sizing.toPreviewDisplayRatio
import id.fichy.camera.core.state.CameraStateStore
import kotlinx.coroutines.CancellationException

internal class Camera2PreviewStarter(
    private val textureViewController: TexturePreviewRenderer,
    private val permissionChecker: CameraPermissionChecker,
    private val lensRegistry: CameraLensResolver,
    private val resources: Camera2SessionResources,
    private val sessionFactory: Camera2SessionFactory,
    private val previewSession: PreviewSessionController,
    private val stateMachine: CameraStateStore,
    private val analysisSourceFactory: (Size, FrameAnalysisConfig) -> AnalysisFrameSource,
    private val onDeviceLost: () -> Unit,
    private val isRecordingPaused: () -> Boolean,
) {
    suspend fun open(config: CameraConfig): CameraResult<Unit> {
        if (!permissionChecker.has(Manifest.permission.CAMERA)) {
            closeResources()
            return failure(CameraError.PermissionDenied)
        }

        val id = lensRegistry.idFor(config.lens) ?: run {
            closeResources()
            return failure(CameraError.LensUnavailable)
        }

        return try {
            textureViewController.awaitAvailable()
            closeResources()

            val characteristics = lensRegistry.characteristics(id)
            val map = requireNotNull(
                characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP),
            )
            resources.previewSize = selectPreviewSize(
                map = map,
                chars = characteristics,
                targetAspect = config.streamConfig.previewAspectRatio?.toPreviewDisplayRatio()
                    ?: textureViewController.viewAspect(),
                displayRotation = textureViewController.displayRotation(),
            )
            val previewOutputAspect = CameraStreamSizeSelector.outputAspectRatio(resources.previewSize)
            val analysis = config.analysis?.takeIf { config.lens == CameraLens.Back }
            val analysisEnabled = analysis != null
            resources.photoSize = selectPhotoSize(
                map = map,
                preferredAspect = if (analysisEnabled) {
                    previewOutputAspect
                } else {
                    config.streamConfig.photoAspectRatio
                        ?.takeIf { config.streamConfig.cropMode == CropMode.None }
                        ?.toOutputAspectRatio()
                        ?: previewOutputAspect
                },
                preference = config.streamConfig.photoResolution,
            )
            if (analysis != null) {
                CameraStreamSizeSelector.selectAnalysisSize(map, resources.previewSize, analysis.targetLongEdge)?.let { size ->
                    resources.analysisSource = runCatching { analysisSourceFactory(size, analysis) }.getOrNull()
                    resources.analysisSize = size.takeIf { resources.analysisSource != null }
                }
            }
            resources.videoSize = selectVideoSize(
                map = map,
                preferredAspect = config.streamConfig.videoAspectRatio
                    ?.takeIf { config.streamConfig.cropMode == CropMode.None }
                    ?.toOutputAspectRatio()
                    ?: previewOutputAspect,
                preference = config.streamConfig.videoResolution,
            )

            resources.maxZoomRatio = CameraZoomCalculator.maxRatio(characteristics.hardwareMaxZoomRatio())

            resources.cameraDevice = sessionFactory.openDevice(id, onDeviceLost)
            when (val previewResult = previewSession.createPreview()) {
                is CameraResult.Success -> {
                    stateMachine.previewing(
                        config = config,
                        availableLenses = lensRegistry.availableLenses(),
                        resolvedStreamSizes = resources.resolvedStreamSizes(),
                        maxZoomRatio = resources.maxZoomRatio,
                        zoomRatio = resources.zoomRatio,
                    )
                    CameraResult.Success(Unit)
                }

                is CameraResult.Failure -> {
                    closeResources()
                    failure(previewResult.error)
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            closeResources()
            failure(t.toCameraError(CameraError.CameraUnavailable))
        }
    }

    private fun closeResources() {
        if (isRecordingPaused()) resources.closeCamera() else resources.closeAll()
    }

    private suspend fun failure(error: CameraError): CameraResult.Failure {
        stateMachine.failure(error, terminal = true)
        return CameraResult.Failure(error)
    }
}
