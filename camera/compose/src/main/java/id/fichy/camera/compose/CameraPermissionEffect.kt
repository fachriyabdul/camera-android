package id.fichy.camera.compose

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
internal fun rememberCameraPermissionGranted(
    autoRequestPermission: Boolean,
    publish: (CameraPreviewStatus) -> Unit,
): Boolean {
    val context = LocalContext.current
    var granted by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { result ->
        granted = result
        publish(if (result) CameraPreviewStatus.Starting else CameraPreviewStatus.PermissionDenied)
    }

    LaunchedEffect(autoRequestPermission, granted) {
        if (!granted) {
            publish(CameraPreviewStatus.WaitingPermission)
            if (autoRequestPermission) {
                launcher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    return granted
}
