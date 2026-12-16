package id.fichy.camera.core.capture

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PendingSlotTest {
    private val slot = PendingSlot<String>()

    @Test
    fun anEmptySlotTakesNothing() {
        assertNull(slot.take())
    }

    @Test
    fun takingEmptiesTheSlot() {
        slot.set("first")

        assertSame("first", slot.take())
        assertNull(slot.take())
    }

    @Test
    fun clearingTheSameRequestForgetsIt() {
        val request = "request"
        slot.set(request)

        slot.clearIf(request)

        assertNull(slot.take())
    }

    @Test
    fun clearingAnOlderRequestKeepsTheNewerOne() {
        val older = String(charArrayOf('a'))
        val newer = String(charArrayOf('b'))
        slot.set(older)
        slot.set(newer)

        slot.clearIf(older)

        assertSame(newer, slot.take())
    }
}
