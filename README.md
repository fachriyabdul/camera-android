# Fichy Camera

[![Maven Central](https://img.shields.io/maven-central/v/id.fichy.camera/camera-core)](https://central.sonatype.com/artifact/id.fichy.camera/camera-core)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

A Camera2-based camera library for Android with a Compose-first API: preview, photo, video, zoom, frame analysis and receipt detection.

> **Status: 0.x.** The API may still change between releases. Camera flows (preview, capture, recording) are verified manually on devices; only the pure logic (sizing, zoom math, detection, storage) has unit tests.

## Modules

| Artifact | Purpose |
|---|---|
| `id.fichy.camera:camera-core` | Camera engine, preview host, capture, recording, zoom, frame analysis |
| `id.fichy.camera:camera-receipt` | Optional. Receipt quad detection and stability tracking on top of `camera-core` |

Requirements: minSdk 24, Jetpack Compose.

## Install

```kotlin
dependencies {
    implementation("id.fichy.camera:camera-core:0.2.0")
    implementation("id.fichy.camera:camera-receipt:0.2.0") // optional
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
| `analysis` | `null` = off. A `FrameAnalysisConfig(targetLongEdge = 240, maxFps = 12, format = Luma)` emits upright, downscaled frames on `engine.analysisFrames` (back lens only). `format = Rgb` also fills `frame.argb` (ARGB ints, usable with `Bitmap.createBitmap`) |
| `streamConfig.previewAspectRatio` | `null` = full screen. `3:4`, `9:16` or `Custom` shows the preview in that ratio, centered |
| `streamConfig.photoAspectRatio` | `null` = follow the preview: the photo is cropped to what the preview shows. Otherwise a fixed ratio |
| `streamConfig.videoAspectRatio` | `null` = closest available size to the preview. Video is not cropped |
| `streamConfig.cropMode` | With an explicit photo or video ratio: `None` = the sensor's own frame at that ratio (wider than the preview), `ToPreview` = the ratio cut out of what the preview shows. Ignored when the ratio is `null` |
| `streamConfig.previewScaleMode` | `Cover` fills the preview area, `Fit` shows the whole frame |
| `streamConfig.photoResolution` / `videoResolution` | `Auto`, `Lowest`, `Highest` or a `Preset` such as `Fhd1080` |

For a full-screen preview with 3:4 photos, set `previewAspectRatio = null` and `photoAspectRatio = CameraAspectRatio.Ratio3x4`.

## Video

```kotlin
engine.startRecording(VideoRecordingRequest("video_${System.currentTimeMillis()}.mp4"))
// ...
engine.stopRecording() // CameraResult<CapturedMedia>
```

`VideoRecordingRequest` accepts `frameRate`, `bitrate`, `maxDurationMs` and `maxFileSizeKb`. Recording stops on its own when a limit is reached and emits `CameraEvent.RecordingSaved` with the reason.

## Zoom

Pinch-to-zoom is on by default (`CameraPreviewHost(pinchToZoom = false)` turns it off). You can also drive it yourself:

```kotlin
engine.setZoom(2f) // clamped to 1..state.maxZoomRatio
```

`state.zoomRatio` and `state.maxZoomRatio` are observable. Zoom also works while recording.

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

## Receipt detection (optional)

`camera-receipt` finds a receipt-like quadrilateral in analysis frames and tells you when it has been stable long enough to capture:

```kotlin
val detector = ReceiptQuadDetector()
val tracker = QuadStabilityTracker()

// CameraConfig(analysis = FrameAnalysisConfig())
engine.analysisFrames.collect { frame ->
    val quad = detector.detect(frame)
    when (val lock = tracker.update(quad, frame.timestampMillis)) {
        is ReceiptLock.Locked -> engine.capturePhoto(
            PhotoCaptureRequest("receipt.jpg", cropQuad = lock.quad), // perspective-corrected crop
        )
        is ReceiptLock.Tracking -> { /* lock.progress in 0..1 */ }
        ReceiptLock.Searching -> Unit
    }
}
```

`QuadViewMapper` helps draw the quad over the preview.

## Sample app

`samples/` is a small app that exposes every option above on one screen and has a gallery for the captured photos and videos. Run it with `./gradlew :samples:installDebug`.

## Building

```
./gradlew :camera:core:testDebugUnitTest :camera:receipt:testDebugUnitTest
./gradlew :samples:assembleDebug
```

Requires JDK 21.

## License

Apache License 2.0. See [LICENSE](LICENSE).
