# Fichy Camera

[![Maven Central](https://img.shields.io/maven-central/v/id.fichy.camera/camera-core)](https://central.sonatype.com/artifact/id.fichy.camera/camera-core)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

A Camera2-based camera library for Android with a Compose-first API: preview, photo, video, zoom, frame analysis and document detection.

> **Status: 0.x.** The API may still change between releases. Camera flows (preview, capture, recording) are verified manually on devices; only the pure logic (sizing, zoom math, detection, storage) has unit tests.

## Modules

| Artifact | Purpose |
|---|---|
| `id.fichy.camera:camera-core` | Camera engine, `CameraPreviewView`, capture, recording, zoom, frame analysis. No Compose dependency |
| `id.fichy.camera:camera-compose` | Compose API: `rememberCameraEngine`, `CameraPreviewHost`, `CameraOverlayFrameState`. Depends on `camera-core` |
| `id.fichy.camera:camera-document` | Optional. Learned document and receipt quad detection (ONNX Runtime) and stability tracking on top of `camera-core` |

Requirements: minSdk 24. `camera-compose` and `camera-document` need Jetpack Compose.

## Install

```kotlin
dependencies {
    implementation("id.fichy.camera:camera-core:0.5.1")
    implementation("id.fichy.camera:camera-compose:0.5.1")
    implementation("id.fichy.camera:camera-document:0.5.1") // optional
}
```

`camera-core` declares the `CAMERA` permission and marks the camera hardware feature as not required. If you record with audio, declare `RECORD_AUDIO` in your app and request it at runtime. The library requests `CAMERA` itself when the preview starts.

## Quick start

```kotlin
@Composable
fun CameraScreen() {
    val engine = rememberCameraEngine()
    val state by engine.state.collectAsState()
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        CameraPreviewHost(
            engine = engine,
            config = CameraConfig(),
            modifier = Modifier.fillMaxSize(),
        )
        Button(
            enabled = state.canCapturePhoto,
            onClick = {
                scope.launch {
                    engine.capturePhoto(PhotoCaptureRequest("photo_${System.currentTimeMillis()}.jpg"))
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { Text("Capture") }
    }
}
```

`rememberCameraEngine()` creates the engine and releases it when the composable leaves the composition. `CameraPreviewHost` starts and stops the preview with the lifecycle.

Every suspend call returns `CameraResult<T>` (`Success(data)` or `Failure(error)`). Results are also published as events:

```kotlin
LaunchedEffect(engine) {
    engine.events.collect { event ->
        when (event) {
            is CameraEvent.PhotoCaptured -> event.output.uri
            is CameraEvent.RecordingSaved -> event.output.uri
            is CameraEvent.Failure -> event.error
            CameraEvent.RecordingCanceled -> Unit
        }
    }
}
```

## Configuration

`CameraConfig` is passed to `CameraPreviewHost`; changing it restarts the preview.

| Option | Meaning |
|---|---|
| `lens` | `CameraLens.Back` or `CameraLens.Front` |
| `audioMode` | `RecordingAudioMode.Enabled` records audio (needs `RECORD_AUDIO`) |
| `outputRotation` | `Auto` (default): photos and videos follow how the phone is held, even when the screen is locked. `Portrait` / `Landscape`: files are always turned that way. See [Output rotation](#output-rotation) |
| `backgroundRecording` | `Discard` (default), `Save` or `Pause` a running recording when the preview stops. See [Recording when the preview stops](#recording-when-the-preview-stops) |
| `analysis` | `null` = off. A `FrameAnalysisConfig(targetLongEdge = 240, maxFps = 12, format = Luma)` emits upright, downscaled frames on `engine.analysisFrames` (back lens only). `format = Rgb` also fills `frame.argb` (ARGB ints, usable with `Bitmap.createBitmap`) |
| `streamConfig.previewAspectRatio` | `null` = full screen. `3:4`, `9:16` or `Custom` shows the preview in that ratio, centered |
| `streamConfig.photoAspectRatio` | `null` = follow the preview: the photo is cropped to what the preview shows. Otherwise a fixed ratio |
| `streamConfig.videoAspectRatio` | `null` = closest available size to the preview. Video is not cropped |
| `streamConfig.cropMode` | With an explicit photo or video ratio: `None` = the sensor's own frame at that ratio (wider than the preview), `ToPreview` = the ratio cut out of what the preview shows. Ignored when the ratio is `null` |
| `streamConfig.previewScaleMode` | `Cover` fills the preview area, `Fit` shows the whole frame |
| `streamConfig.photoResolution` / `videoResolution` | `Auto`, `Lowest`, `Highest` or a `Preset` such as `Fhd1080` |

## Output rotation

With `outputRotation = OutputRotationMode.Auto`, the default, the orientation sensor decides how files are turned, so a portrait-locked screen still produces landscape photos when the phone is held sideways. A photo uses the orientation at the shutter; a video keeps the orientation it had when recording started. Crops (preview, overlay, `cropQuad`) are applied as seen on screen before the turn, and `analysisFrames` stay aligned with the preview.

`Portrait` and `Landscape` override the orientation. While the phone is held that way the file is upright (either landscape side works); held the other way, the content is turned a quarter so the file still has the requested orientation. The frame is turned, not re-cropped, so a crop with another shape (`ToPreview`, an overlay frame or `cropQuad`) keeps that shape.

The library does not lock the screen. To keep the preview from rotating, set `android:screenOrientation="portrait"` on your activity. Apps targeting API 36 or higher have that setting ignored on screens with a smallest width of 600dp or more.

## Aspect ratios and CropMode

The preview and the saved files have separate ratios, so a full-screen preview can still produce 3:4 files. `cropMode` decides what "3:4" means when the photo or video ratio is set explicitly:

| Preview | Photo / video ratio | `cropMode` | File content |
|---|---|---|---|
| Full screen | `null` | any | What the preview shows. The photo is cropped to it |
| Full screen | 3:4 | `None` (default) | The sensor's own 3:4 frame. Wider than what the preview showed |
| Full screen | 3:4 | `ToPreview` | A 3:4 area cut out of what the preview showed. The file matches the screen |
| `Fit` scale mode | any | any | Whole frame; nothing is cut |

```kotlin
val sensorThreeByFour = CameraConfig(
    streamConfig = CameraStreamConfig(
        previewAspectRatio = null,
        photoAspectRatio = CameraAspectRatio.Ratio3x4,
        cropMode = CropMode.None,
    ),
)

val whatYouSeeThreeByFour = sensorThreeByFour.copy(
    streamConfig = sensorThreeByFour.streamConfig.copy(cropMode = CropMode.ToPreview),
)
```

Photos are cropped by the library. **Videos are not**: `MediaRecorder` cannot cut frames. For a video whose preview and frame differ, `CapturedMedia.visibleRegion` is a `NormalizedRect` (0..1, origin top-left, measured on the upright frame) with the part the preview showed; it is `null` when the file already matches. Feed it to your own transcoder, for example the `Crop` effect of Media3 Transformer, to get a video that matches the screen.

```kotlin
is CameraEvent.RecordingSaved -> event.output.visibleRegion?.let { region ->
    region.left; region.top; region.right; region.bottom
}
```

## Frame analysis

Set `analysis` to receive camera frames without touching Camera2. It is off (`null`) by default and works on the back lens only.

```kotlin
CameraConfig(
    analysis = FrameAnalysisConfig(
        targetLongEdge = 480,
        maxFps = 10,
        format = AnalysisFormat.Rgb,
    ),
)
```

| Field | Default | Meaning |
|---|---|---|
| `targetLongEdge` | 240 | Longest side of the emitted frame in pixels (16..4096). The camera stream is chosen with at least `max(640, targetLongEdge)` on its long edge |
| `maxFps` | 12 | Upper bound on frames per second (1..60) |
| `format` | `Luma` | `Luma` fills `frame.luma` only. `Rgb` also fills `frame.argb`, which costs more CPU |

Every `LumaFrame` is upright, so no rotation is needed. If your collector is slower than the camera, old frames are dropped.

```kotlin
engine.analysisFrames.collect { frame ->
    val bitmap = frame.argb?.let {
        Bitmap.createBitmap(it, frame.width, frame.height, Bitmap.Config.ARGB_8888)
    }
}
```

Sizes to start from: 240 for receipt detection (what `camera-document` is tuned for), around 480 for faces, 720 to 1280 for barcodes, and an RGB frame at your model's input size for object detection. These are starting points, not guarantees; test on your devices.

## Photo options

```kotlin
engine.capturePhoto(
    PhotoCaptureRequest(
        displayName = "photo.jpg",
        maxFileSizeKb = 800,
        cropQuad = quad,
    ),
)
```

- `maxFileSizeKb`: lowers the JPEG quality step by step until the file fits; fails with `FileWriteFailed` if it cannot at the minimum quality.
- `cropQuad`: a `NormalizedQuad` cut out with perspective correction.
- `displayName` is the file name, extension included. `CaptureMetadata` is deprecated and ignored: the mime type always describes the encoded file.

To crop to an area of your own UI, mark it with `cameraOverlayFrame`. The photo is cut to that area when no `cropQuad` is given:

```kotlin
val frameState = rememberCameraOverlayFrameState()

CameraPreviewHost(
    engine = engine,
    overlayFrameState = frameState,
    modifier = Modifier.fillMaxSize(),
    overlay = {
        Box(Modifier.align(Alignment.Center).size(280.dp, 180.dp).cameraOverlayFrame(frameState))
    },
)
```

## Changing things at runtime

```kotlin
engine.switchLens()
engine.setLens(CameraLens.Front)
engine.updateStreamConfig(newStreamConfig)
engine.pausePreview()
engine.resumePreview()
engine.getResolutionCapabilities(CameraLens.Back, streamConfig)
```

`state` exposes ready-made flags: `canCapturePhoto`, `canStartRecording`, `canStopRecording`, `canSwitchLens`, plus `isRecording`, `recording` (elapsed time and limits), `availableLenses`, `resolvedStreamSizes` and `zoomRatio`. `getResolutionCapabilities` lists the photo and video resolutions the device offers for a lens.

## Permission and status

`CameraPreviewHost` asks for `CAMERA` itself (`autoRequestPermission = true`). Follow it with `onPreviewStatusChanged`:

```kotlin
CameraPreviewHost(
    engine = engine,
    onPreviewStatusChanged = { status ->
        when (status) {
            CameraPreviewStatus.WaitingPermission,
            CameraPreviewStatus.PermissionDenied,
            CameraPreviewStatus.Starting,
            CameraPreviewStatus.Previewing -> Unit
            is CameraPreviewStatus.Error -> status.error
        }
    },
)
```

## Errors

Failures are values, not exceptions: `CameraResult.Failure(error)` and `CameraEvent.Failure(error)` carry a `CameraError`: `PermissionDenied`, `CameraUnavailable`, `LensUnavailable`, `PreviewUnavailable`, `InvalidConfig`, `StorageUnavailable`, `FileWriteFailed`, `CaptureFailed`, `RecordingStartFailed`, `RecordingStopFailed`, `AlreadyRecording`, `NotRecording`, `MicrophoneUnavailable`, `FocusUnavailable` and `Unknown(cause)`. A `when` over `CameraError` without an `else` branch needs a case for `FocusUnavailable`.

If the camera is taken by another app or disconnects after it opened, a running recording follows `backgroundRecording`, the state becomes `CameraEngineStatus.Failed(CameraUnavailable)`, and a `Failure` event is sent. The preview starts again the next time the host returns to the foreground.

## Without Compose

```kotlin
val view = CameraPreviewView(context)
view.bind(lifecycleOwner, engine, CameraConfig())
```

`CameraPreviewView` starts and stops the preview with the lifecycle owner. Create the engine with `CameraEngineFactory.create(context)` and call `engine.release()` when you are done.

## Video

```kotlin
engine.startRecording(VideoRecordingRequest("video_${System.currentTimeMillis()}.mp4"))
// ...
engine.stopRecording() // CameraResult<CapturedMedia>
```

`VideoRecordingRequest` accepts `frameRate`, `bitrate` (`Auto` or `Fixed(bitsPerSecond)`), `maxDurationMs` and `maxFileSizeKb`. Recording stops on its own when a limit is reached and emits `CameraEvent.RecordingSaved` with the reason. 

### Recording when the preview stops

`CameraConfig.backgroundRecording` decides what happens to a running recording when the preview stops (the app goes to the background, `stopPreview()`) or the camera is taken away:

| Mode | Behavior |
|---|---|
| `Discard` (default) | The file is dropped and `RecordingCanceled` is emitted |
| `Save` | The file is saved and `RecordingSaved` is emitted with `RecordingStopReason.SystemStopped` |
| `Pause` | The recorder is paused and the camera closed. The next `startPreview` with the same surface and config continues into the same file. Meanwhile `state.recording.isPaused` is `true` and `stopRecording()` or `cancelRecording()` still work |

With `Pause`, the recording is saved instead if `release()` is called, if `startPreview` gets a different surface or config, or if the recording cannot be resumed. If the system kills the process while paused, the MP4 is never finalized and is lost. `release()` with `Save` also saves; with `Discard` it discards. Collect `events` for as long as the engine lives, because a collector that stops with the screen misses these events.

## Zoom

Pinch-to-zoom is on by default (`CameraPreviewHost(pinchToZoom = false)` turns it off). You can also drive it yourself:

```kotlin
engine.setZoom(2f) // clamped to 1..state.maxZoomRatio
```

`state.zoomRatio` and `state.maxZoomRatio` are observable. Zoom also works while recording.

## Focus

Tap-to-focus is on by default (`CameraPreviewHost(tapToFocus = false)` turns it off): a tap focuses on that point and keeps the focus there instead of jumping to other objects, and a long press focuses and locks. You can also drive it yourself with coordinates normalized to the preview (0..1):

```kotlin
engine.focusAt(0.5f, 0.4f)
engine.lockFocus()
engine.unlockFocus()
```

`state.focus` is a `FocusState`: `Idle`, `Focusing(x, y)`, `Focused(x, y)`, `Locked(x, y)` or `Failed(x, y)`, so you can draw your own indicator in the `overlay` slot. Locking only holds the focus; exposure and white balance stay automatic. The lock and the focus point stay through photos, recording and zoom, and are cleared by `unlockFocus()`, a lens change or when the camera closes. `focusAt` returns `CameraError.FocusUnavailable` when the tap is outside the visible preview or the camera has no focus regions. If the camera cannot focus on the point within 3 seconds, the state becomes `Failed` and the preview goes back to continuous focus.

## Where files go

The library never decides where media is stored. Captures and recordings are written through a `CameraOutputStore` that you can supply:

```kotlin
interface CameraOutputStore {
    fun create(displayName: String, mimeType: String): PendingCameraOutput
}

interface PendingCameraOutput {
    val uri: Uri            // the camera writes into this
    fun commit(): CapturedMedia
    fun abort()
}
```

`create` is blocking and called off the main thread; throw `IOException` or `SecurityException` on failure. The default, `CacheDirOutputStore`, writes to `<cacheDir>/camera`. Pass your own with `rememberCameraEngine(outputStore = MyStore())` or `CameraEngineFactory.create(context, MyStore())`.

## Document detection (optional)

`camera-document` finds a document or receipt quadrilateral in analysis frames with a learned corner model and tells you when it has been stable long enough to capture. It runs on ONNX Runtime and needs RGB analysis frames and a four-corner heatmap model in ONNX format that you bundle yourself (the library ships no model; check the model's license before redistributing it):

```kotlin
val detector = OnnxDocumentQuadDetector(context.assets.open("corner_model.onnx").use { it.readBytes() })
val tracker = QuadStabilityTracker()

// CameraConfig(analysis = FrameAnalysisConfig(format = AnalysisFormat.Rgb))
engine.analysisFrames.collect { frame ->
    val quad = detector.detect(frame)
    when (val lock = tracker.update(quad, frame.timestampMillis)) {
        is DocumentLock.Locked -> engine.capturePhoto(
            PhotoCaptureRequest("receipt.jpg", cropQuad = lock.quad), // perspective-corrected crop
        )
        is DocumentLock.Tracking -> { /* lock.progress in 0..1 */ }
        DocumentLock.Searching -> Unit
    }
}
```

`detect` returns `null` when fewer than three corners are found with enough confidence, the quad is not convex or it is too small; `lastRejection` tells which. With three confident corners the fourth is completed as a parallelogram, so a hand covering one corner does not lose the document. Call `close()` when done.

The module depends on ONNX Runtime 1.23.2 (about 30 MB as an AAR across all ABIs; about 7 MB of download for an arm64 device). Newer versions are larger, up to about 59 MB for 1.32.0.

### Model file (required)

The library does not include a model, and `OnnxDocumentQuadDetector` cannot work without one. You must add a model file to your app (for example under `src/main/assets`) and pass its bytes to the constructor.

The detector is built for a corner-heatmap model with this contract:

- Input: one tensor, shape `[1, 3, 256, 256]`, float32, channel order BGR, values scaled to `0..1`.
- Output: one tensor, shape `[1, 4, H, W]`, a heatmap per corner in the order top-left, top-right, bottom-right, bottom-left.

Use a model whose license allows you to ship it in your app, and check that license, including the license of its training data, before you do. This repository does not include or redistribute any model.

`QuadViewMapper` helps draw the quad over the preview.

## Sample app

`samples/` is a small app that exposes every option above on one screen, has a gallery for the captured photos and videos, and a document detection screen. That screen needs the model file at `samples/src/main/assets/document/corner_model.onnx`, which is not in the repository; without it the screen shows "model tidak ada". Run it with `./gradlew :samples:installDebug`.

## Building

```
./gradlew :camera:core:testDebugUnitTest :camera:document:testDebugUnitTest
./gradlew :samples:assembleDebug
```

Requires JDK 21.

## License

Apache License 2.0. See [LICENSE](LICENSE).
