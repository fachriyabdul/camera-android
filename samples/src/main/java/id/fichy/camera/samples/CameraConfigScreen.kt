package id.fichy.camera.samples

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.fichy.camera.core.api.config.CameraAspectRatio
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.CameraResolutionPreference
import id.fichy.camera.core.api.config.CameraResolutionPreset
import id.fichy.camera.core.api.config.AnalysisFormat
import id.fichy.camera.core.api.config.BackgroundRecordingMode
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.api.config.FrameAnalysisConfig
import id.fichy.camera.core.api.config.OutputRotationMode
import id.fichy.camera.core.api.config.PreviewScaleMode
import id.fichy.camera.core.api.config.RecordingAudioMode
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEvent
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.core.ui.CameraPreviewHost
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import id.fichy.camera.core.ui.rememberCameraEngine
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

private val previewOptions = listOf<Pair<String, CameraAspectRatio?>>(
    "Full Screen" to null,
    "3:4" to CameraAspectRatio.Ratio3x4,
    "9:16" to CameraAspectRatio.Ratio9x16,
)

private val captureOptions = listOf<Pair<String, CameraAspectRatio?>>(
    "Ikut preview" to null,
    "3:4" to CameraAspectRatio.Ratio3x4,
    "9:16" to CameraAspectRatio.Ratio9x16,
)

private val resolutionOptions = listOf<Pair<String, CameraResolutionPreference>>(
    "Auto" to CameraResolutionPreference.Auto,
    "Lowest" to CameraResolutionPreference.Lowest,
    "720p" to CameraResolutionPreference.Preset(CameraResolutionPreset.Hd720),
    "1080p" to CameraResolutionPreference.Preset(CameraResolutionPreset.Fhd1080),
    "4K" to CameraResolutionPreference.Preset(CameraResolutionPreset.Uhd4K),
    "Highest" to CameraResolutionPreference.Highest,
)

@Composable
fun CameraConfigScreen(
    initialConfig: CameraConfig,
    onConfigChange: (CameraConfig) -> Unit,
    onOpenGallery: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = rememberCameraEngine()
    val state by engine.state.collectAsState()

    var config by remember { mutableStateOf(initialConfig) }
    LaunchedEffect(config) { onConfigChange(config) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var showPanel by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("Siap") }
    var analysisInfo by remember { mutableStateOf("Analisis: menunggu frame") }

    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        config = config.copy(audioMode = if (granted) RecordingAudioMode.Enabled else RecordingAudioMode.Disabled)
    }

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

    fun <T> CameraResult<T>.report(label: String) {
        if (this is CameraResult.Failure) message = "$label gagal: $error"
    }

    val zoomRequests = remember {
        MutableSharedFlow<Float>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    LaunchedEffect(engine) {
        zoomRequests.collect { engine.setZoom(it).report("Zoom") }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CameraPreviewHost(
            engine = engine,
            config = config,
            modifier = Modifier.fillMaxSize(),
            overlay = {
                val focus = state.focus
                val point = when (focus) {
                    is FocusState.Focusing -> focus.x to focus.y
                    is FocusState.Focused -> focus.x to focus.y
                    is FocusState.Locked -> focus.x to focus.y
                    else -> null
                }
                if (point != null) BoxWithConstraints(Modifier.fillMaxSize()) {
                    val ring = 64.dp
                    Box(
                        Modifier
                            .offset(maxWidth * point.first - ring / 2, maxHeight * point.second - ring / 2)
                            .size(ring)
                            .border(2.dp, if (focus is FocusState.Locked) Color.Yellow else Color.White, CircleShape),
                    )
                }
            },
        )

        if (state.focus is FocusState.Locked) TextButton(
            onClick = { scope.launch { engine.unlockFocus().report("Unlock fokus") } },
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding(),
        ) { Text("Buka kunci fokus") }

        TextButton(
            onClick = { showPanel = !showPanel },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding(),
        ) { Text(if (showPanel) "Sembunyikan" else "Pengaturan") }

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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = state.canCapturePhoto,
                    onClick = {
                        scope.launch {
                            engine.capturePhoto(PhotoCaptureRequest("photo_${System.currentTimeMillis()}.jpg"))
                                .report("Foto")
                        }
                    },
                ) { Text("Foto") }
                Button(
                    enabled = state.canStartRecording || state.canStopRecording,
                    onClick = {
                        scope.launch {
                            if (state.isRecording) {
                                engine.stopRecording().report("Stop")
                            } else {
                                engine.startRecording(
                                    VideoRecordingRequest("video_${System.currentTimeMillis()}.mp4"),
                                ).report("Rekam")
                            }
                        }
                    },
                ) { Text(if (state.isRecording) "Stop" else "Rekam") }
                Button(enabled = !state.isRecording, onClick = onOpenGallery) { Text("Galeri") }
            }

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

            Option("Lensa") {
                listOf("Back" to CameraLens.Back, "Front" to CameraLens.Front).forEach { (label, lens) ->
                    Chip(label, config.lens == lens) { config = config.copy(lens = lens) }
                }
            }
            Option("Skala preview") {
                PreviewScaleMode.entries.forEach { mode ->
                    Chip(mode.name, config.streamConfig.previewScaleMode == mode) {
                        config = config.copy(streamConfig = config.streamConfig.copy(previewScaleMode = mode))
                    }
                }
            }
            Option("Preview") {
                previewOptions.forEach { (label, ratio) ->
                    Chip(label, config.streamConfig.previewAspectRatio == ratio) {
                        config = config.copy(streamConfig = config.streamConfig.copy(previewAspectRatio = ratio))
                    }
                }
            }
            Option("Hasil foto & video") {
                captureOptions.forEach { (label, ratio) ->
                    Chip(label, config.streamConfig.photoAspectRatio == ratio) {
                        config = config.copy(
                            streamConfig = config.streamConfig.copy(photoAspectRatio = ratio, videoAspectRatio = ratio),
                        )
                    }
                }
            }
            Option("Mode crop") {
                CropMode.entries.forEach { mode ->
                    Chip(mode.name, config.streamConfig.cropMode == mode) {
                        config = config.copy(streamConfig = config.streamConfig.copy(cropMode = mode))
                    }
                }
            }
            Option("Resolusi foto") {
                resolutionOptions.forEach { (label, pref) ->
                    Chip(label, config.streamConfig.photoResolution == pref) {
                        config = config.copy(streamConfig = config.streamConfig.copy(photoResolution = pref))
                    }
                }
            }
            Option("Resolusi video") {
                resolutionOptions.forEach { (label, pref) ->
                    Chip(label, config.streamConfig.videoResolution == pref) {
                        config = config.copy(streamConfig = config.streamConfig.copy(videoResolution = pref))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(
                    checked = config.audioMode == RecordingAudioMode.Enabled,
                    onCheckedChange = { on ->
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        when {
                            !on -> config = config.copy(audioMode = RecordingAudioMode.Disabled)
                            granted -> config = config.copy(audioMode = RecordingAudioMode.Enabled)
                            else -> audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
                Text("Audio video")
            }
            Option("Orientasi hasil") {
                OutputRotationMode.entries.forEach { mode ->
                    Chip(mode.name, config.outputRotation == mode) {
                        config = config.copy(outputRotation = mode)
                    }
                }
            }
            Option("Rekaman saat background") {
                BackgroundRecordingMode.entries.forEach { mode ->
                    Chip(mode.name, config.backgroundRecording == mode) {
                        config = config.copy(backgroundRecording = mode)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(
                    checked = config.analysis != null,
                    onCheckedChange = { config = config.copy(analysis = if (it) FrameAnalysisConfig() else null) },
                )
                Text("Frame analysis (lensa belakang)")
            }
            config.analysis?.let { analysis ->
                Option("Sisi terpanjang analisis") {
                    listOf(240, 480, 720, 1280).forEach { edge ->
                        Chip("$edge px", analysis.targetLongEdge == edge) {
                            config = config.copy(analysis = analysis.copy(targetLongEdge = edge))
                        }
                    }
                }
                Option("Format analisis") {
                    AnalysisFormat.entries.forEach { format ->
                        Chip(format.name, analysis.format == format) {
                            config = config.copy(analysis = analysis.copy(format = format))
                        }
                    }
                }
                Text(analysisInfo, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Option(title: String, chips: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) { chips() }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

