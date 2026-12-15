package id.fichy.camera.core.preview

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DisplayRotationTest {
    @Test
    fun applicationContextHasADisplayRotation() {
        assertEquals(Surface.ROTATION_0, RuntimeEnvironment.getApplication().displayRotation)
    }
}
