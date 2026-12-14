package id.fichy.core.camera.api.engine

import android.content.Context
import id.fichy.core.camera.api.storage.CacheDirOutputStore
import id.fichy.core.camera.api.storage.CameraOutputStore
import id.fichy.core.camera.camera2.controller.Camera2Engine

object CameraEngineFactory {
    fun create(
        context: Context,
        outputStore: CameraOutputStore = CacheDirOutputStore(context),
    ): CameraEngine = Camera2Engine(
        context = context,
        outputStore = outputStore,
    )
}
