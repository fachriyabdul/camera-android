package id.fichy.camera.core.preview

import android.view.TextureView

internal class TextureListenerChain(
    private val textureView: TextureView,
) {
    var active: TextureView.SurfaceTextureListener? = null
        private set

    var delegate: TextureView.SurfaceTextureListener? = null
        private set

    fun install(listener: TextureView.SurfaceTextureListener) {
        val current = textureView.surfaceTextureListener
        if (current !== active) delegate = current
        active = listener
        textureView.surfaceTextureListener = listener
    }

    fun remove(listener: TextureView.SurfaceTextureListener?) {
        if (listener != null && textureView.surfaceTextureListener === listener) {
            textureView.surfaceTextureListener = delegate
            delegate = null
        }
        if (active === listener) {
            active = null
        }
    }
}
