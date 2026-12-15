package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CaptureRequest
import id.fichy.camera.core.focus.FocusRegion
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusSettingTest {
    private val continuous = CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE

    @Test
    fun defaultSettingKeepsTheDefaultMode() {
        assertEquals(continuous, FocusSetting().afMode(continuous))
    }

    @Test
    fun lockedSettingUsesAutoMode() {
        assertEquals(CaptureRequest.CONTROL_AF_MODE_AUTO, FocusSetting(locked = true).afMode(continuous))
    }

    @Test
    fun regionWithoutLockKeepsTheDefaultMode() {
        assertEquals(continuous, FocusSetting(region = FocusRegion(0, 0, 10, 10)).afMode(continuous))
    }
}
