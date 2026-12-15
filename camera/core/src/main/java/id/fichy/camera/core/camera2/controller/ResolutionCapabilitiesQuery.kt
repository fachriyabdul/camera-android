package id.fichy.camera.core.camera2.controller

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.content.Context
import id.fichy.camera.core.api.config.CameraAspectRatio
import id.fichy.camera.core.api.config.CameraResolutionCapabilities
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.state.CameraLens
import id.fichy.camera.core.camera2.device.CameraLensResolver
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.sizing.CameraStreamSizeSelector
import id.fichy.camera.core.sizing.toOutputAspectRatio
import kotlinx.coroutines.CancellationException

internal class ResolutionCapabilitiesQuery(
    private val runtime: EngineRuntime,
) {
    private val lensResolver by lazy {
        CameraLensResolver(runtime.context.getSystemService(Context.CAMERA_SERVICE) as CameraManager)
    }

    suspend fun resolve(
        lens: CameraLens,
        streamConfig: CameraStreamConfig,
    ): CameraResult<CameraResolutionCapabilities> =
        runtime.command {
            runtime.onEngineThread {
                try {
                    val id = lensResolver.idFor(lens)
                        ?: return@onEngineThread CameraResult.Failure(CameraError.LensUnavailable)
                    val map = lensResolver.characteristics(id)
                        .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                        ?: return@onEngineThread CameraResult.Failure(CameraError.CameraUnavailable)
                    CameraResult.Success(
                        CameraStreamSizeSelector.resolutionCapabilities(
                            map = map,
                            photoAspect = streamConfig.photoAspectRatio?.toOutputAspectRatio()
                                ?: CameraAspectRatio.Ratio3x4.toOutputAspectRatio(),
                            videoAspect = streamConfig.videoAspectRatio?.toOutputAspectRatio()
                                ?: CameraAspectRatio.Ratio9x16.toOutputAspectRatio(),
                        ),
                    )
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    CameraResult.Failure(t.toCameraError(CameraError.CameraUnavailable))
                }
            }
        }
}
