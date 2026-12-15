package id.fichy.camera.core.preview

import android.content.Context
import android.graphics.SurfaceTexture
import android.util.Size
import android.view.Surface
import android.view.TextureView
import id.fichy.camera.core.api.config.PreviewScaleMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import kotlin.math.max

internal class TexturePreviewRenderer(
    private val context: Context,
    private val textureView: TextureView,
    private val mainExecutor: Executor,
    private val onTextureDestroyed: () -> Unit,
    private val availableTimeoutMs: Long = AVAILABLE_TIMEOUT_MS,
) {
    private var latestPreviewSize = Size(0, 0)
    private var latestPreviewScaleMode = PreviewScaleMode.Cover
    private var latestSensorOrientationDegrees = 0

    @Volatile
    private var latestTransformSnapshot: PreviewTransformSnapshot? = null

    private val listenerChain = TextureListenerChain(textureView)
    private val surfaceCache = PreviewSurfaceCache(textureView)

    suspend fun awaitAvailable() {
        withTimeoutOrNull(availableTimeoutMs) { awaitViewReady() }
            ?: throw IllegalStateException("Preview surface not available")
    }

    fun clearListener() {
        val listener = listenerChain.active
        mainExecutor.execute {
            listenerChain.remove(listener)
        }
    }

    fun surface(previewSize: Size): Surface? = surfaceCache.surface(previewSize)

    fun viewAspect(): Float {
        val width = max(textureView.width, 1)
        val height = max(textureView.height, 1)
        return width.toFloat() / height.toFloat()
    }

    fun displayRotation(): Int = context.displayRotation

    fun currentTransformSnapshot(): PreviewTransformSnapshot? = latestTransformSnapshot

    fun postTransform(
        previewSize: Size,
        previewScaleMode: PreviewScaleMode,
        sensorOrientationDegrees: Int,
    ) {
        latestPreviewSize = previewSize
        latestPreviewScaleMode = previewScaleMode
        latestSensorOrientationDegrees = sensorOrientationDegrees
        mainExecutor.execute { applyTransform() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun awaitViewReady() {
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { cont ->
                val listener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        listenerChain.delegate?.onSurfaceTextureAvailable(surface, width, height)
                        if (textureView.isReady && cont.isActive) {
                            cont.resume(Unit) { _, _, _ -> }
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        listenerChain.delegate?.onSurfaceTextureSizeChanged(surface, width, height)
                        applyTransform()
                        if (textureView.isReady && cont.isActive) {
                            cont.resume(Unit) { _, _, _ -> }
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        onTextureDestroyed()
                        return listenerChain.delegate?.onSurfaceTextureDestroyed(surface) ?: true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                        listenerChain.delegate?.onSurfaceTextureUpdated(surface)
                    }
                }
                listenerChain.install(listener)
                if (textureView.isReady && cont.isActive) {
                    cont.resume(Unit) { _, _, _ -> }
                }
                cont.invokeOnCancellation {
                    mainExecutor.execute {
                        listenerChain.remove(listener)
                    }
                }
            }
        }
    }

    private fun applyTransform() {
        val previewSize = latestPreviewSize
        if (previewSize.width == 0 || previewSize.height == 0) {
            latestTransformSnapshot = null
            return
        }
        if (textureView.width <= 0 || textureView.height <= 0) {
            latestTransformSnapshot = null
            return
        }

        val transform = TexturePreviewLayoutCalculator.calculate(
            viewWidth = textureView.width,
            viewHeight = textureView.height,
            previewWidth = previewSize.width,
            previewHeight = previewSize.height,
            displayRotation = context.displayRotation,
            sensorOrientationDegrees = latestSensorOrientationDegrees,
            scaleMode = latestPreviewScaleMode,
        )
        latestTransformSnapshot = PreviewTransformSnapshot(
            viewWidth = textureView.width,
            viewHeight = textureView.height,
            bufferWidth = transform.bufferWidth,
            bufferHeight = transform.bufferHeight,
            scale = transform.scale,
            dx = transform.dx,
            dy = transform.dy,
            rotationDegrees = transform.rotationDegrees,
        )
        textureView.setTransform(previewTransformMatrix(textureView.width, textureView.height, transform))
    }

    private val TextureView.isReady: Boolean
        get() = isAvailable && width > 0 && height > 0

    private companion object {
        const val AVAILABLE_TIMEOUT_MS = 10_000L
    }
}
