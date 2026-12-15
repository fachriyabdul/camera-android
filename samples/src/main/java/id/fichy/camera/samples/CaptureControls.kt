package id.fichy.camera.samples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.VideoRecordingRequest
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraEngineState
import kotlinx.coroutines.launch

internal fun <T> CameraResult<T>.failureMessage(label: String): String? =
    (this as? CameraResult.Failure)?.let { "$label gagal: ${it.error}" }

@Composable
internal fun CaptureControls(
    engine: CameraEngine,
    state: CameraEngineState,
    onMessage: (String) -> Unit,
    onOpenGallery: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = state.canCapturePhoto,
            onClick = {
                scope.launch {
                    engine.capturePhoto(PhotoCaptureRequest("photo_${System.currentTimeMillis()}.jpg"))
                        .failureMessage("Foto")?.let(onMessage)
                }
            },
        ) { Text("Foto") }
        Button(
            enabled = state.canStartRecording || state.canStopRecording,
            onClick = {
                scope.launch {
                    val result = if (state.isRecording) {
                        engine.stopRecording().failureMessage("Stop")
                    } else {
                        engine.startRecording(
                            VideoRecordingRequest("video_${System.currentTimeMillis()}.mp4"),
                        ).failureMessage("Rekam")
                    }
                    result?.let(onMessage)
                }
            },
        ) { Text(if (state.isRecording) "Stop" else "Rekam") }
        Button(enabled = !state.isRecording, onClick = onOpenGallery) { Text("Galeri") }
    }
}
