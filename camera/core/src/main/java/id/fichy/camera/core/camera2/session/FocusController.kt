package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCharacteristics
import android.os.Build
import android.view.Surface
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.FocusState
import id.fichy.camera.core.camera2.device.supportsFocusRegion
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.focus.FocusPointMapper
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.state.CameraStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class FocusController(
    private val resources: Camera2SessionResources,
    private val previewSession: PreviewSessionController,
    private val textureViewController: TexturePreviewRenderer,
    private val characteristicsProvider: () -> CameraCharacteristics?,
    private val isFront: () -> Boolean,
    private val stateMachine: CameraStateStore,
) {
    suspend fun focusAt(x: Float, y: Float): CameraResult<Unit> {
        val characteristics = characteristicsProvider()
        if (characteristics == null || !characteristics.supportsFocusRegion()) {
            return CameraResult.Failure(CameraError.FocusUnavailable)
        }
        val active = characteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            ?: return CameraResult.Failure(CameraError.FocusUnavailable)
        val point = FocusPointMapper.toSensorPoint(
            x = x,
            y = y,
            transform = textureViewController.currentTransformSnapshot(),
            sensorToDisplayDegrees = sensorToDisplayDegrees(characteristics),
            mirrored = isFront(),
            zoomRatio = FocusPointMapper.effectiveZoom(Build.VERSION.SDK_INT, resources.zoomRatio),
            activeAspect = active.width().toFloat() / active.height(),
            streamAspect = resources.previewSize.takeIf { it.height > 0 }
                ?.let { it.width.toFloat() / it.height },
        ) ?: return CameraResult.Failure(CameraError.FocusUnavailable)
        val region = FocusPointMapper.regionAround(
            point = point,
            activeLeft = active.left,
            activeTop = active.top,
            activeWidth = active.width(),
            activeHeight = active.height(),
        )

        val previousSetting = resources.focus
        val previousState = stateMachine.state.value.focus
        stateMachine.focusChanged(FocusState.Focusing(x, y))
        return try {
            when (val result = previewSession.runAutofocus(region)) {
                is CameraResult.Failure -> {
                    previewSession.applyFocus(previousSetting)
                    stateMachine.focusChanged(previousState)
                    result
                }

                is CameraResult.Success -> when (result.data) {
                    FocusOutcome.Focused -> {
                        previewSession.applyFocus(FocusSetting(region = region)).also { applied ->
                            stateMachine.focusChanged(
                                if (applied is CameraResult.Success) FocusState.Focused(x, y) else previousState,
                            )
                        }
                    }

                    FocusOutcome.NotFocused -> {
                        previewSession.applyFocus(FocusSetting())
                        stateMachine.focusChanged(FocusState.Failed(x, y))
                        CameraResult.Success(Unit)
                    }
                }
            }
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                previewSession.applyFocus(previousSetting)
                stateMachine.focusChanged(previousState)
            }
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    fun lock(): CameraResult<Unit> {
        if (characteristicsProvider()?.supportsFocusRegion() != true) {
            return CameraResult.Failure(CameraError.FocusUnavailable)
        }
        val current = stateMachine.state.value.focus
        val (x, y) = when (current) {
            is FocusState.Focused -> current.x to current.y
            is FocusState.Locked -> current.x to current.y
            is FocusState.Failed -> current.x to current.y
            else -> CENTER to CENTER
        }
        return previewSession.applyFocus(resources.focus.copy(locked = true)).also { result ->
            if (result is CameraResult.Success) stateMachine.focusChanged(FocusState.Locked(x, y))
        }
    }

    fun unlock(): CameraResult<Unit> =
        previewSession.applyFocus(FocusSetting()).also { result ->
            if (result is CameraResult.Success) stateMachine.focusChanged(FocusState.Idle)
        }

    private fun sensorToDisplayDegrees(characteristics: CameraCharacteristics): Int {
        val sensor = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val display = when (textureViewController.displayRotation()) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return if (isFront()) (sensor + display) % 360 else (sensor - display + 360) % 360
    }

    private companion object {
        const val CENTER = 0.5f
    }
}
