package id.fichy.camera.core.ui

import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.engine.CameraPreviewSurface
import id.fichy.camera.core.api.result.CameraResult
import kotlinx.coroutines.awaitCancellation

@Composable
internal fun PreviewSessionEffect(
    engine: CameraEngine,
    textureView: TextureView?,
    permissionGranted: Boolean,
    config: CameraConfig,
    overlayFrameState: CameraOverlayFrameState?,
    publish: (CameraPreviewStatus) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOverlayFrameState by rememberUpdatedState(overlayFrameState)

    LaunchedEffect(
        engine,
        textureView,
        lifecycleOwner,
        permissionGranted,
        config,
        overlayFrameState,
    ) {
        val view = textureView ?: return@LaunchedEffect
        if (!permissionGranted) return@LaunchedEffect

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            publish(CameraPreviewStatus.Starting)
            val result = engine.startPreview(
                config = config,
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
