package id.fichy.camera.core.recording

import android.net.Uri
import android.util.Size
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class RecorderAudioQualityTest {
    @Test
    fun audioIsNotLeftAtTheTelephonyDefaults() {
        val context = RuntimeEnvironment.getApplication()
        val controller = MediaRecorderController(context) { 0 }

        val recorder = controller.prepareRecorder(
            outputUri = Uri.fromFile(File(context.cacheDir, "audio.mp4")),
            size = Size(1280, 720),
            frameRate = 30,
            bitRate = 3_500_000,
            maxDurationMs = null,
            maxFileSizeKb = null,
            audioEnabled = true,
            onLimitReached = {},
        )

        val shadow = shadowOf(recorder)
        assertEquals(44_100, shadow.audioSamplingRate)
        assertEquals(128_000, shadow.audioEncodingBitRate)
        controller.release()
    }
}
