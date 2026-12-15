package id.fichy.camera.samples

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.fichy.camera.core.api.config.BackgroundRecordingMode
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.OutputRotationMode
import id.fichy.camera.core.api.config.RecordingAudioMode

@Composable
internal fun RecordingOptions(
    config: CameraConfig,
    onChange: (CameraConfig) -> Unit,
) {
    val context = LocalContext.current
    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onChange(config.copy(audioMode = if (granted) RecordingAudioMode.Enabled else RecordingAudioMode.Disabled))
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Switch(
            checked = config.audioMode == RecordingAudioMode.Enabled,
            onCheckedChange = { on ->
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                when {
                    !on -> onChange(config.copy(audioMode = RecordingAudioMode.Disabled))
                    granted -> onChange(config.copy(audioMode = RecordingAudioMode.Enabled))
                    else -> audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
        Text("Audio video")
    }
    ChoiceOption("Orientasi hasil", enumChoices<OutputRotationMode>(), { config.outputRotation == it }) {
        onChange(config.copy(outputRotation = it))
    }
    ChoiceOption(
        "Rekaman saat background",
        enumChoices<BackgroundRecordingMode>(),
        { config.backgroundRecording == it },
    ) { onChange(config.copy(backgroundRecording = it)) }
}
