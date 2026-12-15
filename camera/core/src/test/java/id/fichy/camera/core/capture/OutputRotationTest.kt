package id.fichy.camera.core.capture

import id.fichy.camera.core.api.config.CameraConfig
import id.fichy.camera.core.api.config.OutputRotationMode
import id.fichy.camera.core.api.media.NormalizedRect
import id.fichy.camera.core.recording.VideoVisibleRegion
import org.junit.Assert.assertEquals
import org.junit.Test

class OutputRotationTest {
    @Test
    fun outputFollowsTheDeviceByDefault() {
        assertEquals(OutputRotationMode.Auto, CameraConfig().outputRotation)
    }

    @Test
    fun deviceTiltSnapsToQuarterTurnsWithHysteresis() {
        assertEquals(0, snapDeviceDegrees(raw = 50, current = 0))
        assertEquals(90, snapDeviceDegrees(raw = 60, current = 0))
        assertEquals(90, snapDeviceDegrees(raw = 40, current = 90))
        assertEquals(0, snapDeviceDegrees(raw = 350, current = 0))
        assertEquals(0, snapDeviceDegrees(raw = 320, current = 0))
        assertEquals(270, snapDeviceDegrees(raw = 290, current = 0))
        assertEquals(180, snapDeviceDegrees(raw = -1, current = 180))
        assertEquals(90, snapDeviceDegrees(raw = 80, current = null))
        assertEquals(null, snapDeviceDegrees(raw = -1, current = null))
    }

    @Test
    fun forcedModesFollowTheDeviceOnlyWhenItMatches() {
        val portraitNatural = { degrees: Int -> degrees % 180 == 0 }

        fun pick(mode: OutputRotationMode, device: Int?) = outputDeviceDegrees(mode, device, portraitNatural)

        assertEquals(90, pick(OutputRotationMode.Auto, 90))
        assertEquals(null, pick(OutputRotationMode.Auto, null))
        assertEquals(180, pick(OutputRotationMode.Portrait, 180))
        assertEquals(0, pick(OutputRotationMode.Portrait, 270))
        assertEquals(270, pick(OutputRotationMode.Landscape, 270))
        assertEquals(90, pick(OutputRotationMode.Landscape, 0))
        assertEquals(90, pick(OutputRotationMode.Landscape, null))
    }

    @Test
    fun turnFromPreviewIsZeroWhenTheDisplayRotatesWithTheDevice() {
        assertEquals(90, turnFromPreview(displayDegrees = 0, deviceDegrees = 90))
        assertEquals(0, turnFromPreview(displayDegrees = 270, deviceDegrees = 90))
        assertEquals(0, turnFromPreview(displayDegrees = 90, deviceDegrees = null))
    }

    @Test
    fun visibleRegionOfATurnedRecordingUsesTheTurnedViewShape() {
        val region = VideoVisibleRegion.compute(
            videoWidth = 1600,
            videoHeight = 900,
            rotationDegrees = 0,
            viewAspect = 0.5f,
            targetAspect = null,
            turned = true,
        )

        assertEquals(NormalizedRect(0f, 0.055555552f, 1f, 0.9444444f).top, region!!.top, 0.001f)
        assertEquals(0f, region.left, 0.001f)
    }
}
