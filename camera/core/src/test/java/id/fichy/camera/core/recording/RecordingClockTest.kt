package id.fichy.camera.core.recording

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingClockTest {
    @Test
    fun elapsedExcludesPausedTime() {
        val clock = RecordingClock()
        clock.start(1_000)
        clock.pause(3_000)
        clock.pause(4_000)
        assertEquals(2_000L, clock.elapsed(9_000))
        clock.resume(10_000)
        clock.resume(11_000)
        assertEquals(4_000L, clock.elapsed(12_000))
    }

    @Test
    fun startResetsEarlierRecording() {
        val clock = RecordingClock()
        clock.start(0)
        clock.pause(5_000)
        clock.start(6_000)
        assertEquals(1_000L, clock.elapsed(7_000))
    }
}
