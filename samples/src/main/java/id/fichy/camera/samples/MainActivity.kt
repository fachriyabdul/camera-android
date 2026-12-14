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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                var config by remember { mutableStateOf(CameraConfig()) }
                var showGallery by remember { mutableStateOf(false) }
                if (showGallery) {
                    GalleryScreen(onBack = { showGallery = false })
                } else {
                    CameraConfigScreen(
                        initialConfig = config,
                        onConfigChange = { config = it },
                        onOpenGallery = { showGallery = true },
                    )
                }
            }
        }
    }
}
