package id.fichy.camera.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import id.fichy.camera.core.api.engine.CameraEngine
import id.fichy.camera.core.api.state.FocusState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class FocusTapDispatcher(
    private val engine: CameraEngine,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    fun tap(x: Float, y: Float) {
        job?.cancel()
        job = scope.launch { engine.focusAt(x, y) }
    }

    fun longPress(x: Float, y: Float) {
        job?.cancel()
        job = scope.launch {
            engine.focusAt(x, y)
            if (engine.state.value.focus is FocusState.Focused) engine.lockFocus()
        }
    }
}

@Composable
internal fun rememberFocusTapDispatcher(engine: CameraEngine): FocusTapDispatcher {
    val scope = rememberCoroutineScope()
    return remember(engine, scope) { FocusTapDispatcher(engine, scope) }
}

internal fun Modifier.tapToFocus(
    enabled: Boolean,
    dispatcher: FocusTapDispatcher,
): Modifier = pointerInput(enabled, dispatcher) {
    if (!enabled) return@pointerInput
    detectTapGestures(
        onTap = { offset -> dispatcher.tap(offset.x / size.width, offset.y / size.height) },
        onLongPress = { offset -> dispatcher.longPress(offset.x / size.width, offset.y / size.height) },
    )
}
