package id.fichy.camera.core.api.engine

import android.content.Context
import id.fichy.camera.core.api.storage.CacheDirOutputStore
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.camera2.controller.Camera2Engine

object CameraEngineFactory {

    fun create(
        context: Context,
        outputStore: CameraOutputStore = CacheDirOutputStore(context),
    ): CameraEngine = Camera2Engine(
        context = context,
        outputStore = outputStore,
    )
}

