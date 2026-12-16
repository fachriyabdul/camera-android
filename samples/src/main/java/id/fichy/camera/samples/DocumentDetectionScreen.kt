package id.fichy.camera.samples

import android.os.SystemClock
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
import id.fichy.camera.core.api.config.FrameGrabConfig
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.PhotoSource
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.quality.DocumentPhotoInspector
import id.fichy.camera.document.quality.QualityGateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val AUTO_CAPTURE_COOLDOWN_MILLIS = 1_500L
private const val RETRY_GATE_WAIT_MILLIS = 4_000L
private const val RETRY_POLL_MILLIS = 100L
private const val INSPECTION_DECODE_EDGE = 1568
private const val DEFAULT_ANALYSIS_FPS = 12
private const val GRAB_ANALYSIS_FPS = 6

@Composable
internal fun DocumentDetectionScreen(onBack: () -> Unit) {
    val engine = rememberCameraEngine()
    val state by engine.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val mlDetector = remember(context) { loadMlDetector(context) }
    DisposableEffect(mlDetector) { onDispose { mlDetector?.close() } }
    val scanner = remember(mlDetector) { DocumentScanner(mlDetector) }
    val log = remember(mlDetector) { DocumentLog(mlDetector != null) }
    val focusThrottle = remember { FocusThrottle() }
    var useFrameGrab by remember { mutableStateOf(false) }
    val grabNow by rememberUpdatedState(useFrameGrab)
    val config = remember(useFrameGrab) {
        CameraConfig(
            analysis = FrameAnalysisConfig(
                format = AnalysisFormat.Rgb,
                sharpness = true,
                maxFps = if (useFrameGrab) GRAB_ANALYSIS_FPS else DEFAULT_ANALYSIS_FPS,
                frameGrab = if (useFrameGrab) FrameGrabConfig() else null,
            ),
        )
    }

    var snapshot by remember { mutableStateOf<ScanSnapshot?>(null) }
    var autoCapture by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var focusing by remember { mutableStateOf(false) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var message by remember { mutableStateOf("Arahkan kamera ke dokumen") }
    var result by remember { mutableStateOf<DocumentResult?>(null) }
    var showLog by remember { mutableStateOf(false) }
    val autoCaptureNow by rememberUpdatedState(autoCapture)
    val latestSnapshot by rememberUpdatedState(snapshot)
    val latestViewSize by rememberUpdatedState(viewSize)

    fun currentTarget(): FocusTarget? =
        latestSnapshot?.focusTarget(latestViewSize.width.toFloat(), latestViewSize.height.toFloat())

    suspend fun shoot(quad: NormalizedQuad?, label: String, frameTimestamp: Long?): DocumentShot? {
        val outcome = engine.capturePhoto(
            PhotoCaptureRequest(
                displayName = "document_${System.currentTimeMillis()}.jpg",
                cropQuad = quad,
                limitMotionBlur = true,
                source = if (grabNow) PhotoSource.StreamFrame(frameTimestamp) else PhotoSource.FullProcessing,
            ),
        )
        return when (outcome) {
            is CameraResult.Success -> withContext(Dispatchers.IO) {
                outcome.data.uri.path?.let { path ->
                    decodeSampled(File(path), INSPECTION_DECODE_EDGE)?.let { bitmap ->
                        DocumentShot(outcome.data, bitmap, DocumentPhotoInspector.inspect(bitmap))
                    }
                }
            }?.also { log.add("foto $label: ${it.logLine()}") } ?: run {
                log.add("foto $label: tidak bisa dibaca")
                null
            }

            is CameraResult.Failure -> {
                message = "Foto gagal: ${outcome.error}"
                log.add("foto $label gagal: ${outcome.error}")
                null
            }
        }
    }

    suspend fun awaitReadyGate(): Pair<NormalizedQuad, Long>? {
        val deadline = SystemClock.elapsedRealtime() + RETRY_GATE_WAIT_MILLIS
        while (SystemClock.elapsedRealtime() < deadline) {
            val current = snapshot
            val lock = current?.lock
            val gate = current?.gate
            if (lock is DocumentLock.Locked && (gate == QualityGateState.Ready || gate == QualityGateState.TimedOut)) {
                return lock.quad to current.timestamp
            }
            delay(RETRY_POLL_MILLIS)
        }
        return null
    }

    fun capture(quad: NormalizedQuad?, auto: Boolean, frameTimestamp: Long?) {
        if (capturing) return
        capturing = true
        scope.launch {
            val focusWasLocked = engine.state.value.focus is FocusState.Locked
            val trigger = latestSnapshot
            log.add("ambil auto=$auto sumber=${if (grabNow) "frame" else "isp"} gate=${trigger?.gate ?: "-"} tajam preview=${trigger?.sharpness.sharpnessText()}")
            if (!grabNow) {
                if (auto) engine.lockFocus() else currentTarget()?.let { engine.focusAt(it.x, it.y) }
            }
            var best = shoot(quad, "1", frameTimestamp)
            var retried = false
            val first = best
            if (auto && first != null && !first.quality.isAcceptable) {
                message = "Foto kurang jelas, menunggu HP stabil"
                log.add("foto 1 ditolak, menunggu gate untuk ulang")
                scanner.reset()
                snapshot = null
                val retry = awaitReadyGate()
                if (retry == null) log.add("ulang dilewati: gate tidak siap")
                val second = retry?.let { shoot(it.first, "2", it.second) }
                if (second != null) {
                    retried = true
                    best = keepBetter(first, second)
                    log.add("dipilih foto ${if (best === first) "1" else "2"}")
                }
            }
            if (auto && !grabNow && !focusWasLocked) engine.unlockFocus()
            best?.let { shot ->
                result = DocumentResult(shot.bitmap)
                message = shot.summary(retried)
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
            log.noteScan(scanned)
            val lock = scanned.lock
            val settled = lock is DocumentLock.Locked && engine.state.value.focus is FocusState.Focused
            val target = scanned.focusTarget(latestViewSize.width.toFloat(), latestViewSize.height.toFloat())
            val canRefocus = target != null && !focusing && !capturing && !settled
            if (canRefocus && focusThrottle.shouldRefocus(target, scanned.timestamp)) {
                focusing = true
                scope.launch {
                    engine.focusAt(target.x, target.y)
                    focusing = false
                }
            }
            val gate = scanned.gate
            val gateOpen = gate == QualityGateState.Ready || gate == QualityGateState.TimedOut
            if (autoCaptureNow && lock is DocumentLock.Locked && gateOpen) capture(lock.quad, auto = true, frameTimestamp = scanned.timestamp)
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

        Row(modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()) {
            TextButton(onClick = onBack) { Text("Kembali") }
            TextButton(onClick = { showLog = true }) { Text("Log (${log.size})") }
        }

        if (showLog) DocumentLogSheet(log = log, onDismiss = { showLog = false })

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
                        capture(
                            (lock as? DocumentLock.Locked)?.quad ?: (lock as? DocumentLock.Tracking)?.quad,
                            auto = false,
                            frameTimestamp = snapshot?.timestamp,
                        )
                    },
                ) { Text("Ambil") }
                Text("Otomatis", style = MaterialTheme.typography.labelMedium)
                Switch(checked = autoCapture, onCheckedChange = { autoCapture = it })
                Text("Frame grab", style = MaterialTheme.typography.labelMedium)
                Switch(checked = useFrameGrab, onCheckedChange = { useFrameGrab = it })
            }
        }
    }
}
