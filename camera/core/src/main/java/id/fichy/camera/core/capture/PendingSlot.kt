package id.fichy.camera.core.capture

internal class PendingSlot<T : Any> {
    private var value: T? = null

    @Synchronized
    fun set(next: T) {
        value = next
    }

    @Synchronized
    fun take(): T? {
        val current = value
        value = null
        return current
    }

    @Synchronized
    fun clearIf(expected: T) {
        if (value === expected) value = null
    }
}
