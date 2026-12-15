package id.fichy.camera.core.preview

import android.graphics.SurfaceTexture
import android.util.Size
import android.view.Surface
import android.view.TextureView

internal class PreviewSurfaceCache(
    private val textureView: TextureView,
) {
    private var cachedSurface: Surface? = null
    private var cachedTexture: SurfaceTexture? = null

    @Synchronized
    fun surface(previewSize: Size): Surface? {
        val surfaceTexture = textureView.surfaceTexture ?: return null
        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        if (cachedTexture !== surfaceTexture || cachedSurface?.isValid != true) {
            cachedSurface?.release()
            cachedSurface = Surface(surfaceTexture)
            cachedTexture = surfaceTexture
        }
        return cachedSurface
    }
}
