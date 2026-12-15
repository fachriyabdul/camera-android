package id.fichy.camera.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.api.overlay.CameraOverlayFrameProvider

@Stable
class CameraOverlayFrameState : CameraOverlayFrameProvider {
    @Volatile
    private var textureBounds: LayoutBounds? = null

    @Volatile
    private var overlayBounds: LayoutBounds? = null

    override fun currentFrame(): CameraOverlayFrame? {
        val texture = textureBounds ?: return null
        val overlay = overlayBounds ?: return null
        val frame = CameraOverlayFrame(
            left = overlay.left - texture.left,
            top = overlay.top - texture.top,
            right = overlay.right - texture.left,
            bottom = overlay.bottom - texture.top,
        )
        return frame.takeIf { it.isValid }
    }

    internal fun updateTextureBounds(bounds: Rect) {
        updateTextureBounds(
            left = bounds.left,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom,
        )
    }

    internal fun updateTextureBounds(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        textureBounds = LayoutBounds(left, top, right, bottom).takeIf { it.isValid }
    }

    internal fun updateOverlayBounds(bounds: Rect) {
        updateOverlayBounds(
            left = bounds.left,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom,
        )
    }

    internal fun updateOverlayBounds(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        overlayBounds = LayoutBounds(left, top, right, bottom).takeIf { it.isValid }
    }

    internal fun clearTextureBounds() {
        textureBounds = null
    }

    internal fun clearOverlayBounds() {
        overlayBounds = null
    }
}

@Composable
fun rememberCameraOverlayFrameState(): CameraOverlayFrameState =
    remember { CameraOverlayFrameState() }

fun Modifier.cameraOverlayFrame(state: CameraOverlayFrameState): Modifier =
    this.then(CameraOverlayFrameElement(state))

private data class LayoutBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    private val width: Float
        get() = right - left

    private val height: Float
        get() = bottom - top

    val isValid: Boolean
        get() = left.isFinite() &&
            top.isFinite() &&
            right.isFinite() &&
            bottom.isFinite() &&
            width > 0f &&
            height > 0f
}

private data class CameraOverlayFrameElement(
    val state: CameraOverlayFrameState,
) : ModifierNodeElement<CameraOverlayFrameNode>() {
    override fun create(): CameraOverlayFrameNode =
        CameraOverlayFrameNode(state)

    override fun update(node: CameraOverlayFrameNode) {
        node.updateState(state)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "cameraOverlayFrame"
        properties["state"] = state
    }
}

private class CameraOverlayFrameNode(
    private var state: CameraOverlayFrameState,
) : Modifier.Node(),
    GlobalPositionAwareModifierNode {

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        state.updateOverlayBounds(coordinates.boundsInRoot())
    }

    override fun onDetach() {
        state.clearOverlayBounds()
    }

    fun updateState(newState: CameraOverlayFrameState) {
        if (state === newState) return
        state.clearOverlayBounds()
        state = newState
    }
}
