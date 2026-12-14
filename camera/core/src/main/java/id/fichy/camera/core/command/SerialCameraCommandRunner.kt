package id.fichy.camera.core.command

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SerialCameraCommandRunner {
    private val mutex = Mutex()

    suspend fun <T> run(block: suspend () -> T): T =
        mutex.withLock {
            block()
        }
}
