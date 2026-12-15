package id.fichy.camera.core.preview

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface

internal val Context.displayRotation: Int
    get() {
        val own = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { display }.getOrNull()
        } else {
            null
        }
        val target = own ?: getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        return target?.rotation ?: Surface.ROTATION_0
    }
