package id.fichy.camera.core.camera2.session

import android.util.Range
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AeFpsRangeSelectorTest {

    @Test
    fun picksTheFixed30Range() {
        val ranges = listOf(Range(15, 30), Range(30, 30), Range(60, 60))

        assertEquals(Range(30, 30), selectFixed30FpsRange(ranges))
    }

    @Test
    fun returnsNullWithoutAFixed30Range() {
        assertNull(selectFixed30FpsRange(listOf(Range(15, 30), Range(24, 24))))
    }

    @Test
    fun returnsNullForNoRanges() {
        assertNull(selectFixed30FpsRange(emptyList()))
    }
}
