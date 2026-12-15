package id.fichy.camera.samples

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.state.CameraEvent
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.compose.CameraPreviewHost
import id.fichy.camera.compose.rememberCameraEngine
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

@Composable
fun CameraConfigScreen(
    initialConfig: CameraConfig,
    onConfigChange: (CameraConfig) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenDocument: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val engine = rememberCameraEngine()
    val state by engine.state.collectAsState()

    var config by remember { mutableStateOf(initialConfig) }
    LaunchedEffect(config) { onConfigChange(config) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var showPanel by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("Siap") }
    var analysisInfo by remember { mutableStateOf("Analisis: menunggu frame") }

    LaunchedEffect(state.zoomRatio) { zoom = state.zoomRatio }

    LaunchedEffect(engine) {
        engine.analysisFrames.collect { frame ->
            val kind = if (frame.argb != null) "Rgb" else "Luma"
            analysisInfo = "Analisis: ${frame.width}x${frame.height} $kind"
        }
    }

    LaunchedEffect(engine) {
        engine.events.collect { event ->
            message = when (event) {
                is CameraEvent.PhotoCaptured -> "Foto: ${event.output.uri.path} (${event.output.sizeBytes} B)"
                is CameraEvent.RecordingSaved -> "Video: ${event.output.uri.path} (${event.output.durationMs} ms)"
                CameraEvent.RecordingCanceled -> "Rekaman dibatalkan"
                is CameraEvent.Failure -> "Gagal: ${event.error}"
            }
        }
    }

    val zoomRequests = remember {
        MutableSharedFlow<Float>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    LaunchedEffect(engine) {
        zoomRequests.collect { engine.setZoom(it).failureMessage("Zoom")?.let { text -> message = text } }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CameraPreviewHost(
            engine = engine,
            config = config,
            modifier = Modifier.fillMaxSize(),
            overlay = { FocusRingOverlay(state.focus) },
        )

        if (state.focus is FocusState.Locked) TextButton(
            onClick = {
                scope.launch { engine.unlockFocus().failureMessage("Unlock fokus")?.let { message = it } }
            },
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding(),
        ) { Text("Buka kunci fokus") }

        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding()) {
            TextButton(onClick = onOpenDocument) { Text("Dokumen") }
            TextButton(onClick = { showPanel = !showPanel }) { Text(if (showPanel) "Sembunyikan" else "Pengaturan") }
        }

        if (showPanel) Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                .navigationBarsPadding()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(message, style = MaterialTheme.typography.bodySmall)
            Text("Status: ${state.status}", style = MaterialTheme.typography.labelSmall)

            CaptureControls(engine, state, onMessage = { message = it }, onOpenGallery = onOpenGallery)

            if (state.maxZoomRatio > 1f) {
                Text("Zoom ${"%.1f".format(zoom)}x", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = zoom,
                    onValueChange = {
                        zoom = it
                        zoomRequests.tryEmit(it)
                    },
                    valueRange = 1f..state.maxZoomRatio,
                )
            }

            StreamOptions(config) { config = it }
            RecordingOptions(config) { config = it }
            AnalysisOptions(config, analysisInfo) { config = it }
        }
    }
}
