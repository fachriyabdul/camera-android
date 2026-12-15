package id.fichy.camera.core.camera2.controller
import id.fichy.camera.core.camera2.device.CameraLensResolver
import id.fichy.camera.core.camera2.device.CameraPermissionChecker
import id.fichy.camera.core.camera2.device.JpegOrientationCalculator
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.camera2.session.AnalysisFrameSource
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.Camera2PreviewStarter
import id.fichy.camera.core.camera2.session.PreviewSessionController
import id.fichy.camera.core.capture.PhotoCaptureSession
import id.fichy.camera.core.concurrency.CameraThreadContext
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.recording.VideoRecordingSession
import id.fichy.camera.core.state.CameraStateStore
import id.fichy.camera.core.api.storage.CameraOutputStore

import android.content.Context
import android.hardware.camera2.CameraManager
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.api.state.RecordingStopReason
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.capture.JpegPhotoProcessor
import id.fichy.camera.core.capture.PreviewCrop
import id.fichy.camera.core.sizing.toPreviewDisplayRatio
import id.fichy.camera.core.capture.viewOverlayFrameProvider
import id.fichy.camera.core.recording.MediaRecorderController

internal class Camera2EngineGraph(
    context: Context,
    outputStore: CameraOutputStore,
    previewSurface: CameraPreviewSurface,
    executionContext: CameraThreadContext,
    stateStore: CameraStateStore,
    cameraConfigProvider: () -> CameraConfig,
    onTextureDestroyed: () -> Unit,
    onAnalysisFrame: (LumaFrame) -> Unit,
    onRecordingLimitReached: (RecordingStopReason) -> Unit,
    onDeviceLost: () -> Unit,
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val stateMachine = stateStore
    val permissionChecker = CameraPermissionChecker(context)
    val lensRegistry = CameraLensResolver(cameraManager)
    val sessionFactory = Camera2SessionFactory(
        cameraManager = cameraManager,
        backgroundHandler = executionContext.backgroundHandler,
        mainExecutor = executionContext.mainExecutor,
    )

    private val orientation = JpegOrientationCalculator(
        context = context,
        lensRegistry = lensRegistry,
        lensProvider = { cameraConfigProvider().lens },
    )
    private val videoPipeline = MediaRecorderController(
        context = context,
        orientationHintProvider = { orientation.jpegOrientation() },
    )
    val resources = Camera2SessionResources(videoPipeline)
    val textureViewController = TexturePreviewRenderer(
        context = context,
        textureView = previewSurface.textureView,
        mainExecutor = executionContext.mainExecutor,
        onTextureDestroyed = onTextureDestroyed,
    )
    private val imagePipeline = JpegPhotoProcessor(
        context = context,
        outputStore = outputStore,
        overlayFrameProvider = previewSurface.overlayFrameProvider
            ?: previewSurface.overlayFrame?.let {
                viewOverlayFrameProvider(previewSurface.textureView, it)
            },
        previewTransformProvider = { textureViewController.currentTransformSnapshot() },
        rotationProvider = { orientation.jpegOrientation() },
        isFrontProvider = { cameraConfigProvider().lens == CameraLens.Front },
        previewCropProvider = {
            val stream = cameraConfigProvider().streamConfig
            val ratio = stream.photoAspectRatio
            when {
                ratio == null -> PreviewCrop(null)
                stream.cropMode == CropMode.ToPreview -> PreviewCrop(ratio.toPreviewDisplayRatio())
                else -> null
            }
        },
    )

    val previewSession = PreviewSessionController(
        resources = resources,
        textureViewController = textureViewController,
        sessionFactory = sessionFactory,
        backgroundHandler = executionContext.backgroundHandler,
        characteristicsProvider = { lensRegistry.characteristics(cameraConfigProvider().lens) },
        streamConfigProvider = { cameraConfigProvider().streamConfig },
    )
    val photoCapture = PhotoCaptureSession(
        context = context,
        textureViewController = textureViewController,
        resources = resources,
        sessionFactory = sessionFactory,
        backgroundHandler = executionContext.backgroundHandler,
        scope = executionContext.scope,
        imagePipeline = imagePipeline,
        stateMachine = stateMachine,
        previewSession = previewSession,
        characteristicsProvider = { lensRegistry.characteristics(cameraConfigProvider().lens) },
    )
    val recordingCoordinator = VideoRecordingSession(
        context = context,
        outputStore = outputStore,
        textureViewController = textureViewController,
        resources = resources,
        sessionFactory = sessionFactory,
        backgroundHandler = executionContext.backgroundHandler,
        scope = executionContext.scope,
        permissionChecker = permissionChecker,
        videoPipeline = videoPipeline,
        stateMachine = stateMachine,
        previewSession = previewSession,
        characteristicsProvider = { lensRegistry.characteristics(cameraConfigProvider().lens) },
        onLimitReached = onRecordingLimitReached,
    )
    val previewStarter = Camera2PreviewStarter(
        textureViewController = textureViewController,
        permissionChecker = permissionChecker,
        lensRegistry = lensRegistry,
        resources = resources,
        sessionFactory = sessionFactory,
        previewSession = previewSession,
        stateMachine = stateMachine,
        onDeviceLost = onDeviceLost,
        isRecordingPaused = { recordingCoordinator.paused },
        analysisSourceFactory = { size, analysis ->
            AnalysisFrameSource(
                size = size,
                config = analysis,
                rotationProvider = { orientation.jpegOrientation() },
                previewAspectProvider = {
                    textureViewController.currentTransformSnapshot()
                        ?.takeIf { it.isValid }
                        ?.let { it.bufferWidth / it.bufferHeight }
                },
                onFrame = onAnalysisFrame,
            )
        },
    )
}
