package id.fichy.camera.core.capture

import android.media.ImageReader
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class StillReaderProvider(
    private val resources: Camera2SessionResources,
    private val imagePipeline: JpegPhotoProcessor,
    private val scope: CoroutineScope,
) {
    fun create(): ImageReader {
        close()
        val size = resources.photoSize
        require(size.width > 0 && size.height > 0) { "Invalid photo size" }
        return imagePipeline.newImageReader(
            w = size.width,
            h = size.height,
        ) { image ->
            scope.launch { imagePipeline.handleStill(image) }
        }.also { reader ->
            resources.imageReader = reader
        }
    }

    fun close() {
        runCatching { resources.imageReader?.close() }
        resources.imageReader = null
    }
}
