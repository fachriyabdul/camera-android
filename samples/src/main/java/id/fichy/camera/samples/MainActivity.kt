package id.fichy.camera.samples

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import id.fichy.camera.core.api.config.CameraConfig

private enum class SampleScreen { Config, Gallery, Document }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                var config by remember { mutableStateOf(CameraConfig()) }
                var screen by remember { mutableStateOf(SampleScreen.Config) }
                when (screen) {
                    SampleScreen.Gallery -> GalleryScreen(onBack = { screen = SampleScreen.Config })
                    SampleScreen.Document -> DocumentDetectionScreen(onBack = { screen = SampleScreen.Config })
                    SampleScreen.Config -> CameraConfigScreen(
                        initialConfig = config,
                        onConfigChange = { config = it },
                        onOpenGallery = { screen = SampleScreen.Gallery },
                        onOpenDocument = { screen = SampleScreen.Document },
                    )
                }
            }
        }
    }
}
