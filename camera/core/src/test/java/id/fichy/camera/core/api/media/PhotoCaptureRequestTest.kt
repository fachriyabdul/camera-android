package id.fichy.camera.core.api.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCaptureRequestTest {

    @Test
    fun limitMotionBlurIsOffByDefault() {
        assertFalse(PhotoCaptureRequest("photo.jpg").limitMotionBlur)
    }

    @Test
    fun limitMotionBlurCanBeRequested() {
        assertTrue(PhotoCaptureRequest("photo.jpg", limitMotionBlur = true).limitMotionBlur)
    }
}
