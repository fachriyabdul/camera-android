package id.fichy.camera.core.camera2.session

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class FrameGrabBufferTest {
    private fun frame(timestamp: Long, fill: Int = 0) = GrabbedFrame(
        timestampMillis = timestamp,
        width = 4,
        height = 2,
        nv21 = ByteArray(12) { fill.toByte() },
        rotationDegrees = 90,
    )

    @Test
    fun anEmptyBufferFindsNothing() {
        assertNull(FrameGrabBuffer(3).find(null))
        assertNull(FrameGrabBuffer(3).find(5L))
    }

    @Test
    fun withoutATimestampTheNewestFrameIsReturned() {
        val buffer = FrameGrabBuffer(3)
        buffer.add(frame(10))
        buffer.add(frame(20))

        assertEquals(20L, buffer.find(null)?.timestampMillis)
    }

    @Test
    fun aTimestampFindsExactlyThatFrame() {
        val buffer = FrameGrabBuffer(3)
        buffer.add(frame(10, fill = 1))
        buffer.add(frame(20, fill = 2))

        val found = buffer.find(10L)

        assertEquals(10L, found?.timestampMillis)
        assertEquals(90, found?.rotationDegrees)
        assertEquals(1.toByte(), found?.nv21?.first())
    }

    @Test
    fun aTimestampThatWasEvictedOrNeverSeenFindsNothing() {
        val buffer = FrameGrabBuffer(2)
        buffer.add(frame(10))
        buffer.add(frame(20))
        buffer.add(frame(30))

        assertNull(buffer.find(10L))
        assertNull(buffer.find(25L))
    }

    @Test
    fun theOldestFrameIsEvictedAndHandedBackForReuse() {
        val buffer = FrameGrabBuffer(2)
        val first = frame(10)
        assertNull(buffer.add(first))
        assertNull(buffer.add(frame(20)))

        assertSame(first, buffer.add(frame(30)))
    }

    @Test
    fun aFoundFrameIsACopyThatLaterWritesCannotChange() {
        val buffer = FrameGrabBuffer(2)
        val stored = frame(10, fill = 7)
        buffer.add(stored)

        val found = requireNotNull(buffer.find(10L))
        stored.nv21.fill(0)

        assertArrayEquals(ByteArray(12) { 7 }, found.nv21)
    }

    @Test
    fun clearForgetsEveryFrame() {
        val buffer = FrameGrabBuffer(2)
        buffer.add(frame(10))

        buffer.clear()

        assertNull(buffer.find(null))
    }
}
