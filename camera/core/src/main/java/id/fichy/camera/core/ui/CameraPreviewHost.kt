package id.fichy.camera.core.ui

import android.content.Context
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraEngineFactory
import id.fichy.camera.core.api.storage.CacheDirOutputStore
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.sizing.toPreviewDisplayRatio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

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
    val latestOnPreviewStatusChanged by rememberUpdatedState(onPreviewStatusChanged)
    val publish: (CameraPreviewStatus) -> Unit = { latestOnPreviewStatusChanged(it) }
    var textureView by remember { mutableStateOf<TextureView?>(null) }
    val engineState by engine.state.collectAsState()
    val latestEngineState by rememberUpdatedState(engineState)
    val focusDispatcher = rememberFocusTapDispatcher(engine)

    val zoomTarget = remember(engine) {
        MutableSharedFlow<Float>(replay = 0, extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    LaunchedEffect(engine) {
        zoomTarget.collect { engine.setZoom(it) }
    }

    DisposableEffect(overlayFrameState) {
        onDispose {
            overlayFrameState?.clearTextureBounds()
        }
    }

    val previewRatio = config.streamConfig.previewAspectRatio?.toPreviewDisplayRatio()
    Box(
        modifier = modifier.pinchToZoom(
            enabled = pinchToZoom,
            currentZoom = { latestEngineState.zoomRatio },
            maxZoom = { latestEngineState.maxZoomRatio },
            zoomTarget = zoomTarget,
        ),
        contentAlignment = Alignment.Center,
    ) {
        val previewModifier = if (previewRatio != null) Modifier.aspectRatio(previewRatio) else Modifier.fillMaxSize()
        Box(modifier = previewModifier.tapToFocus(tapToFocus, focusDispatcher)) {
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

    val permissionGranted = rememberCameraPermissionGranted(autoRequestPermission, publish)

    PreviewSessionEffect(
        engine = engine,
        textureView = textureView,
        permissionGranted = permissionGranted,
        config = config,
        overlayFrameState = overlayFrameState,
        publish = publish,
    )
}
