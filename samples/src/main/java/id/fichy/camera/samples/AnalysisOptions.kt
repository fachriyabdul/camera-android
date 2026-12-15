package id.fichy.camera.samples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import id.fichy.camera.core.api.config.AnalysisFormat
import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.FrameAnalysisConfig

@Composable
internal fun AnalysisOptions(
    config: CameraConfig,
    analysisInfo: String,
    onChange: (CameraConfig) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Switch(
            checked = config.analysis != null,
            onCheckedChange = { onChange(config.copy(analysis = if (it) FrameAnalysisConfig() else null)) },
        )
        Text("Frame analysis (lensa belakang)")
    }
    config.analysis?.let { analysis ->
        ChoiceOption("Sisi terpanjang analisis", analysisEdgeChoices, { analysis.targetLongEdge == it }) {
            onChange(config.copy(analysis = analysis.copy(targetLongEdge = it)))
        }
        ChoiceOption("Format analisis", enumChoices<AnalysisFormat>(), { analysis.format == it }) {
            onChange(config.copy(analysis = analysis.copy(format = it)))
        }
        Text(analysisInfo, style = MaterialTheme.typography.labelSmall)
    }
}
