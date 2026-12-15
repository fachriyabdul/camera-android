package id.fichy.camera.samples

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.fichy.camera.compose.CameraPreviewHost
import id.fichy.camera.compose.rememberCameraEngine
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.config.AnalysisFormat
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.FrameAnalysisConfig
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.document.DocumentLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val AUTO_CAPTURE_COOLDOWN_MILLIS = 1_500L

@Composable
internal fun DocumentDetectionScreen(onBack: () -> Unit) {
    val engine = rememberCameraEngine()
    val state by engine.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val mlDetector = remember(context) { loadMlDetector(context) }
    DisposableEffect(mlDetector) { onDispose { mlDetector?.close() } }
    var useMl by remember { mutableStateOf(false) }
    val scanner = remember(useMl, mlDetector) {
        DocumentScanner(if (useMl && mlDetector != null) MlQuadSource(mlDetector) else ClassicQuadSource())
    }
    val focusThrottle = remember { FocusThrottle() }
    val config = remember(useMl) {
        CameraConfig(analysis = FrameAnalysisConfig(format = if (useMl) AnalysisFormat.Rgb else AnalysisFormat.Luma))
    }

    var snapshot by remember { mutableStateOf<ScanSnapshot?>(null) }
    var autoCapture by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var focusing by remember { mutableStateOf(false) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var message by remember { mutableStateOf("Arahkan kamera ke dokumen") }
    var result by remember { mutableStateOf<DocumentResult?>(null) }
    val autoCaptureNow by rememberUpdatedState(autoCapture)
    val latestSnapshot by rememberUpdatedState(snapshot)
    val latestViewSize by rememberUpdatedState(viewSize)

    fun currentTarget(): FocusTarget? =
        latestSnapshot?.focusTarget(latestViewSize.width.toFloat(), latestViewSize.height.toFloat())

    fun capture(quad: NormalizedQuad?) {
        if (capturing) return
        capturing = true
        scope.launch {
            currentTarget()?.let { engine.focusAt(it.x, it.y) }
            val outcome = engine.capturePhoto(
                PhotoCaptureRequest("document_${System.currentTimeMillis()}.jpg", cropQuad = quad),
            )
            when (outcome) {
                is CameraResult.Success -> {
                    val bitmap = withContext(Dispatchers.IO) {
                        outcome.data.uri.path?.let { decodeSampled(File(it), 1024) }
                    }
                    result = bitmap?.let(::DocumentResult)
                    message = "Foto ${outcome.data.sizeBytes} B"
                }
                is CameraResult.Failure -> message = "Foto gagal: ${outcome.error}"
            }
            scanner.reset()
            delay(AUTO_CAPTURE_COOLDOWN_MILLIS)
            capturing = false
        }
    }

    LaunchedEffect(engine, scanner) {
        engine.analysisFrames.collect { frame ->
            val scanned = withContext(Dispatchers.Default) { scanner.scan(frame) }
            snapshot = scanned
            val target = scanned.focusTarget(latestViewSize.width.toFloat(), latestViewSize.height.toFloat())
            if (target != null && !focusing && !capturing && focusThrottle.shouldRefocus(target, scanned.timestamp)) {
                focusing = true
                scope.launch {
                    engine.focusAt(target.x, target.y)
                    focusing = false
                }
            }
            val lock = scanned.lock
            if (autoCaptureNow && lock is DocumentLock.Locked) capture(lock.quad)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { viewSize = it }) {
        CameraPreviewHost(
            engine = engine,
            config = config,
            modifier = Modifier.fillMaxSize(),
            overlay = {
                DocumentOverlay(snapshot)
                FocusRingOverlay(state.focus)
            },
        )

        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()) {
            Text("Kembali")
        }

        result?.let {
            DocumentResultCard(
                result = it,
                onDismiss = { result = null },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                .navigationBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(snapshot?.describe() ?: "Menunggu frame", style = MaterialTheme.typography.bodySmall)
            Text(message, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = state.canCapturePhoto && !capturing,
                    onClick = {
                        val lock = snapshot?.lock
                        capture((lock as? DocumentLock.Locked)?.quad ?: (lock as? DocumentLock.Tracking)?.quad)
                    },
                ) { Text("Ambil") }
                Text("Otomatis", style = MaterialTheme.typography.labelMedium)
                Switch(checked = autoCapture, onCheckedChange = { autoCapture = it })
                Text(if (mlDetector == null) "ML (model tidak ada)" else "ML", style = MaterialTheme.typography.labelMedium)
                Switch(checked = useMl, enabled = mlDetector != null, onCheckedChange = { useMl = it })
            }
        }
    }
}
