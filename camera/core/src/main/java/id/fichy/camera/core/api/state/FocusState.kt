package id.fichy.camera.core.api.state

sealed interface FocusState {
    data object Idle : FocusState

    data class Focusing(val x: Float, val y: Float) : FocusState

    data class Focused(val x: Float, val y: Float) : FocusState

    data class Locked(val x: Float, val y: Float) : FocusState

    data class Failed(val x: Float, val y: Float) : FocusState
}
