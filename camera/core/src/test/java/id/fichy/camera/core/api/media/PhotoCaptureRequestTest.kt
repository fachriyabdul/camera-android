package id.fichy.camera.core.api.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun photosUseFullProcessingByDefault() {
        assertEquals(PhotoSource.FullProcessing, PhotoCaptureRequest("photo.jpg").source)
    }

    @Test
    fun aStreamFrameCanBeRequestedAtATimestampOrTheNewestOne() {
        assertNull((PhotoSource.StreamFrame() as PhotoSource.StreamFrame).timestampMillis)
        assertEquals(
            PhotoSource.StreamFrame(timestampMillis = 42L),
            PhotoCaptureRequest("photo.jpg", source = PhotoSource.StreamFrame(timestampMillis = 42L)).source,
        )
    }
}
