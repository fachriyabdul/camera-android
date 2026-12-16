package id.fichy.camera.core.camera2.controller
import id.fichy.camera.core.camera2.device.CameraLensResolver
import id.fichy.camera.core.camera2.device.CameraPermissionChecker
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.camera2.session.AnalysisFrameSource
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.Camera2PreviewStarter
import id.fichy.camera.core.camera2.session.FocusController
import id.fichy.camera.core.camera2.session.PreviewSessionController
import id.fichy.camera.core.capture.PhotoCaptureSession
import id.fichy.camera.core.capture.StillReaderProvider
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
import id.fichy.camera.core.capture.JpegPhotoProcessor
import id.fichy.camera.core.capture.photoPreviewCrop
import id.fichy.camera.core.capture.viewOverlayFrameProvider
import id.fichy.camera.core.recording.MediaRecorderController

internal class Camera2EngineGraph(
    context: Context,
    outputStore: CameraOutputStore,
    previewSurface: CameraPreviewSurface,
    private val deviceDegreesProvider: () -> Int?,
    executionContext: CameraThreadContext,
    stateStore: CameraStateStore,
    private val cameraConfigProvider: () -> CameraConfig,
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

    private val orientation = OutputOrientation(
        context = context,
        lensRegistry = lensRegistry,
        cameraConfigProvider = cameraConfigProvider,
        deviceDegreesProvider = deviceDegreesProvider,
    )

    private val videoPipeline = MediaRecorderController(
        context = context,
        orientationHintProvider = { orientation.outputOrientation() },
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
        outputTurnProvider = { orientation.outputTurn() },
        previewCropProvider = { photoPreviewCrop(cameraConfigProvider().streamConfig) },
    )

    private val stillReaders = StillReaderProvider(
        resources = resources,
        imagePipeline = imagePipeline,
        scope = executionContext.scope,
    )

    val previewSession = PreviewSessionController(
        resources = resources,
        textureViewController = textureViewController,
        sessionFactory = sessionFactory,
        backgroundHandler = executionContext.backgroundHandler,
        characteristicsProvider = { lensRegistry.characteristics(cameraConfigProvider().lens) },
        streamConfigProvider = { cameraConfigProvider().streamConfig },
        stillReaders = stillReaders,
    )
    val focus = FocusController(
        resources = resources,
        previewSession = previewSession,
        textureViewController = textureViewController,
        characteristicsProvider = { lensRegistry.characteristics(cameraConfigProvider().lens) },
        isFront = { cameraConfigProvider().lens == CameraLens.Front },
        stateMachine = stateMachine,
    )
    val photoCapture = PhotoCaptureSession(
        context = context,
        textureViewController = textureViewController,
        resources = resources,
        sessionFactory = sessionFactory,
        backgroundHandler = executionContext.backgroundHandler,
        imagePipeline = imagePipeline,
        stillReaders = stillReaders,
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
        isTurnedFromPreview = { orientation.outputTurn() % 180 != 0 },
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
