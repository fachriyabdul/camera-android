package id.fichy.camera.core.api.engine

import android.content.Context
import id.fichy.camera.core.api.storage.CacheDirOutputStore
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.camera2.controller.Camera2Engine

object CameraEngineFactory {
    /**
     * The engine keeps [context] and the preview TextureView until [CameraEngine.release] is called,
     * so always release it. Pass an Activity (or other UI) context: the display rotation is read from it.
     */
    fun create(
        context: Context,
        outputStore: CameraOutputStore = CacheDirOutputStore(context),
    ): CameraEngine = Camera2Engine(
        context = context,
        outputStore = outputStore,
    )
}
