package id.fichy.core.camera.view

import android.content.Context
import android.util.AttributeSet
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import id.fichy.core.camera.api.config.CameraConfig
import id.fichy.core.camera.api.engine.CameraEngine
import id.fichy.core.camera.api.engine.CameraPreviewSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

class CameraPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val textureView = TextureView(context).apply {
        layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }
    private var bindJob: Job? = null

    init {
        addView(textureView)
    }

    fun bind(
        lifecycleOwner: LifecycleOwner,
        engine: CameraEngine,
        config: CameraConfig = CameraConfig(),
        overlayFrame: View? = null,
    ) {
        unbind()
        bindJob = lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                engine.startPreview(
                    config = config,
                    previewSurface = CameraPreviewSurface(
                        textureView = textureView,
                        overlayFrame = overlayFrame,
                    ),
                )
                try {
                    awaitCancellation()
                } finally {
                    engine.stopPreview()
                }
            }
        }
    }

    fun unbind() {
        bindJob?.cancel()
        bindJob = null
    }

    override fun onDetachedFromWindow() {
        unbind()
        super.onDetachedFromWindow()
    }
}
