package id.fichy.camera.core.capture

import id.fichy.camera.core.preview.PreviewTransformSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewCropFrameTest {

    private val cover = PreviewTransformSnapshot(
        viewWidth = 1080,
        viewHeight = 2400,
        bufferWidth = 1080f,
        bufferHeight = 1920f,
        scale = 1.25f,
        dx = -135f,
        dy = 0f,
        rotationDegrees = 0f,
    )

    private val fit = PreviewTransformSnapshot(
        viewWidth = 1080,
        viewHeight = 2400,
        bufferWidth = 1080f,
        bufferHeight = 1920f,
        scale = 1f,
        dx = 0f,
        dy = 240f,
        rotationDegrees = 0f,
    )

    @Test
    fun noAspectGivesTheWholeVisibleArea() {
        val frame = previewCropFrame(cover, null)!!
        assertEquals(0f, frame.left, 1e-3f)
        assertEquals(0f, frame.top, 1e-3f)
        assertEquals(1080f, frame.right, 1e-3f)
        assertEquals(2400f, frame.bottom, 1e-3f)
    }

    @Test
    fun aspectIsCenteredInsideTheVisibleArea() {
        val frame = previewCropFrame(cover, 0.75f)!!
        assertEquals(0f, frame.left, 1e-3f)
        assertEquals(1080f, frame.right, 1e-3f)
        assertEquals(480f, frame.top, 1e-3f)
        assertEquals(1920f, frame.bottom, 1e-3f)
    }

    @Test
    fun fitModeUsesTheContentNotTheView() {
        val whole = previewCropFrame(fit, null)!!
        assertEquals(240f, whole.top, 1e-3f)
        assertEquals(2160f, whole.bottom, 1e-3f)
        val frame = previewCropFrame(fit, 0.75f)!!
        assertEquals(480f, frame.top, 1e-3f)
        assertEquals(1920f, frame.bottom, 1e-3f)
    }

    @Test
    fun invalidTransformGivesNull() {
        assertNull(previewCropFrame(cover.copy(scale = 0f), null))
    }
}
