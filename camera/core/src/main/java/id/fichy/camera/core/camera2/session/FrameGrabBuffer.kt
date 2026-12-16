package id.fichy.camera.core.camera2.session

internal class GrabbedFrame(
    val timestampMillis: Long,
    val width: Int,
    val height: Int,
    val nv21: ByteArray,
    val rotationDegrees: Int,
)

internal class FrameGrabBuffer(private val capacity: Int) {
    private val frames = ArrayDeque<GrabbedFrame>()

    @Synchronized
    fun add(frame: GrabbedFrame): GrabbedFrame? {
        frames.addLast(frame)
        return if (frames.size > capacity) frames.removeFirst() else null
    }

    @Synchronized
    fun find(timestampMillis: Long?): GrabbedFrame? {
        val found = if (timestampMillis == null) frames.lastOrNull() else frames.firstOrNull { it.timestampMillis == timestampMillis }
        return found?.let {
            GrabbedFrame(it.timestampMillis, it.width, it.height, it.nv21.copyOf(), it.rotationDegrees)
        }
    }

    @Synchronized
    fun clear() {
        frames.clear()
    }
}
