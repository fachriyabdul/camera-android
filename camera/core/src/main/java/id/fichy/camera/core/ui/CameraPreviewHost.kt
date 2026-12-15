package id.fichy.camera.core.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraEngineFactory
import id.fichy.camera.core.api.storage.CacheDirOutputStore
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.core.sizing.toPreviewDisplayRatio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

sealed interface CameraPreviewStatus {
    data object WaitingPermission : CameraPreviewStatus
    data object PermissionDenied : CameraPreviewStatus
    data object Starting : CameraPreviewStatus
    data object Previewing : CameraPreviewStatus

    data class Error(
        val error: CameraError,
    ) : CameraPreviewStatus
}

@Composable
fun rememberCameraEngine(
    outputStore: CameraOutputStore? = null,
    factory: (Context, CameraOutputStore) -> CameraEngine = CameraEngineFactory::create,
): CameraEngine {
    val context = LocalContext.current
    val engine = remember(context, outputStore, factory) {
        factory(context, outputStore ?: CacheDirOutputStore(context))
    }

    DisposableEffect(engine) {
        onDispose {
            CoroutineScope(Dispatchers.Main.immediate).launch {
                engine.release()
            }
        }
    }

    return engine
}

@Composable
fun CameraPreviewHost(
    engine: CameraEngine,
    config: CameraConfig = CameraConfig(),
    modifier: Modifier = Modifier,
    autoRequestPermission: Boolean = true,
    pinchToZoom: Boolean = true,
    tapToFocus: Boolean = true,
    overlayFrameState: CameraOverlayFrameState? = null,
    onPreviewStatusChanged: (CameraPreviewStatus) -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestConfig by rememberUpdatedState(config)
    val latestOverlayFrameState by rememberUpdatedState(overlayFrameState)
    val latestOnPreviewStatusChanged by rememberUpdatedState(onPreviewStatusChanged)
    var textureView by remember { mutableStateOf<TextureView?>(null) }
    val engineState by engine.state.collectAsState()
    val scope = rememberCoroutineScope()
    var focusJob by remember { mutableStateOf<Job?>(null) }
    val latestEngineState by rememberUpdatedState(engineState)

    val zoomTarget = remember(engine) { MutableSharedFlow<Float>(replay = 0, extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST) }
    LaunchedEffect(engine) {
        zoomTarget.collect { engine.setZoom(it) }
    }
    var permissionGranted by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    fun publish(status: CameraPreviewStatus) {
        latestOnPreviewStatusChanged(status)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionGranted = granted
        publish(
            if (granted) {
                CameraPreviewStatus.Starting
            } else {
                CameraPreviewStatus.PermissionDenied
            },
        )
    }

    DisposableEffect(overlayFrameState) {
        onDispose {
            overlayFrameState?.clearTextureBounds()
        }
    }

    val previewRatio = config.streamConfig.previewAspectRatio?.toPreviewDisplayRatio()
    Box(
        modifier = modifier.pointerInput(pinchToZoom) {
            if (!pinchToZoom) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var zoom = latestEngineState.zoomRatio
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.size >= 2) {
                        val change = event.calculateZoom()
                        if (change != 1f) {
                            zoom = (zoom * change).coerceIn(1f, latestEngineState.maxZoomRatio.coerceAtLeast(1f))
                            zoomTarget.tryEmit(zoom)
                            event.changes.forEach { it.consume() }
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val previewModifier = if (previewRatio != null) Modifier.aspectRatio(previewRatio) else Modifier.fillMaxSize()
        Box(
            modifier = previewModifier.pointerInput(tapToFocus, engine) {
                if (!tapToFocus) return@pointerInput
                detectTapGestures(
                    onTap = { offset ->
                        val x = offset.x / size.width
                        val y = offset.y / size.height
                        focusJob?.cancel()
                        focusJob = scope.launch { engine.focusAt(x, y) }
                    },
                    onLongPress = { offset ->
                        val x = offset.x / size.width
                        val y = offset.y / size.height
                        focusJob?.cancel()
                        focusJob = scope.launch {
                            engine.focusAt(x, y)
                            if (engine.state.value.focus is FocusState.Focused) engine.lockFocus()
                        }
                    },
                )
            },
        ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates ->
                    overlayFrameState?.updateTextureBounds(coordinates.boundsInRoot())
                },
            factory = { viewContext ->
                TextureView(viewContext).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    textureView = this
                }
            },
        )

        overlay()
        }
    }

    LaunchedEffect(
        autoRequestPermission,
        permissionGranted,
    ) {
        if (!permissionGranted) {
            publish(CameraPreviewStatus.WaitingPermission)
            if (autoRequestPermission) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    LaunchedEffect(
        engine,
        textureView,
        lifecycleOwner,
        permissionGranted,
        latestConfig,
        overlayFrameState,
    ) {
        val view = textureView ?: return@LaunchedEffect
        if (!permissionGranted) return@LaunchedEffect

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            publish(CameraPreviewStatus.Starting)
            val result = engine.startPreview(
                config = latestConfig,
                previewSurface = CameraPreviewSurface(
                    textureView = view,
                    overlayFrameProvider = latestOverlayFrameState,
                ),
            )
            when (result) {
                is CameraResult.Success -> {
                    publish(CameraPreviewStatus.Previewing)
                    try {
                        awaitCancellation()
                    } finally {
                        engine.stopPreview()
                    }
                }

                is CameraResult.Failure -> {
                    publish(CameraPreviewStatus.Error(result.error))
                }
            }
        }
    }
}

