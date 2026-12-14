package id.fichy.core.camera.api.engine

import android.content.Context
import id.fichy.core.camera.camera2.controller.Camera2Engine
import id.fichy.core.storage.file.FileStorage

object CameraEngineFactory {
    fun create(
        context: Context,
        fileStorage: FileStorage,
    ): CameraEngine = Camera2Engine(
        context = context,
        fileStorage = fileStorage,
    )
}
