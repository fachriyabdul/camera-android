package id.fichy.camera.core.preview

import android.content.Context
import android.os.Build
import android.view.WindowManager

internal val Context.displayRotation: Int
    get() {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display.rotation
        } else {
            @Suppress("DEPRECATION")
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
        }
    }
