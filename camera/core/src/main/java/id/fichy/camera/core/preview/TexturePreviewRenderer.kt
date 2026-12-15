package id.fichy.camera.core.preview

import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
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

    private var activeListener: TextureView.SurfaceTextureListener? = null

    private var delegateListener: TextureView.SurfaceTextureListener? = null

    suspend fun awaitAvailable() {
        withTimeoutOrNull(availableTimeoutMs) { awaitViewReady() }
            ?: throw IllegalStateException("Preview surface not available")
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
                        delegateListener?.onSurfaceTextureAvailable(surface, width, height)
                        if (textureView.isReady && cont.isActive) {
                            cont.resume(Unit) { _, _, _ -> }
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        delegateListener?.onSurfaceTextureSizeChanged(surface, width, height)
                        applyTransform()
                        if (textureView.isReady && cont.isActive) {
                            cont.resume(Unit) { _, _, _ -> }
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        onTextureDestroyed()
                        return delegateListener?.onSurfaceTextureDestroyed(surface) ?: true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                        delegateListener?.onSurfaceTextureUpdated(surface)
                    }
                }
                setActiveListener(listener)
                if (textureView.isReady && cont.isActive) {
                    cont.resume(Unit) { _, _, _ -> }
                }
                cont.invokeOnCancellation {
                    mainExecutor.execute {
                        clearListener(listener)
                    }
                }
            }
        }
    }

    fun clearListener() {
        val listener = activeListener
        mainExecutor.execute {
            clearListener(listener)
        }
    }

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

        val rotation = context.displayRotation
        val transform = TexturePreviewLayoutCalculator.calculate(
            viewWidth = textureView.width,
            viewHeight = textureView.height,
            previewWidth = previewSize.width,
            previewHeight = previewSize.height,
            displayRotation = rotation,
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
        val matrix = Matrix()
        val viewWidth = textureView.width
        val viewHeight = textureView.height
        val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
        val bufferRect = RectF(0f, 0f, transform.bufferWidth, transform.bufferHeight)
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()

        bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
        matrix.setRectToRect(
            viewRect,
            bufferRect,
            Matrix.ScaleToFit.FILL,
        )
        matrix.postScale(transform.scale, transform.scale, centerX, centerY)
        if (transform.rotationDegrees != 0f) {
            matrix.postRotate(transform.rotationDegrees, centerX, centerY)
        }
        textureView.setTransform(matrix)
    }

    private fun setActiveListener(listener: TextureView.SurfaceTextureListener) {
        val current = textureView.surfaceTextureListener
        if (current !== activeListener) delegateListener = current
        activeListener = listener
        textureView.surfaceTextureListener = listener
    }

    private fun clearListener(listener: TextureView.SurfaceTextureListener?) {
        if (listener != null && textureView.surfaceTextureListener === listener) {
            textureView.surfaceTextureListener = delegateListener
            delegateListener = null
        }
        if (activeListener === listener) {
            activeListener = null
        }
    }

    private val TextureView.isReady: Boolean
        get() = isAvailable && width > 0 && height > 0

    private companion object {
        const val AVAILABLE_TIMEOUT_MS = 10_000L
    }
}
