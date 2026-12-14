package id.fichy.core.camera.camera2.device

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

internal class CameraPermissionChecker(
    private val context: Context,
) {
    fun has(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
