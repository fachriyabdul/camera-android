package id.fichy.camera.samples

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.fichy.camera.core.api.state.FocusState

@Composable
internal fun FocusRingOverlay(focus: FocusState) {
    val point = when (focus) {
        is FocusState.Focusing -> focus.x to focus.y
        is FocusState.Focused -> focus.x to focus.y
        is FocusState.Locked -> focus.x to focus.y
        else -> null
    } ?: return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val ring = 64.dp
        Box(
            Modifier
                .offset(maxWidth * point.first - ring / 2, maxHeight * point.second - ring / 2)
                .size(ring)
                .border(2.dp, if (focus is FocusState.Locked) Color.Yellow else Color.White, CircleShape),
        )
    }
}
