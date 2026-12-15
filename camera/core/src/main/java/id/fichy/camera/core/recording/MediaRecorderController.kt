package id.fichy.camera.core.recording

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Size
import android.view.Surface
import id.fichy.camera.core.api.state.RecordingStopReason
import java.io.IOException

@Suppress("DEPRECATION")
internal class MediaRecorderController(
    private val context: Context,
    private val orientationHintProvider: () -> Int,
) {
    private var mediaRecorder: MediaRecorder? = null
    private var lastUri: Uri? = null
    private var outputFileDescriptor: ParcelFileDescriptor? = null

    var orientationHint: Int = 0
        private set

    fun prepareRecorder(
        outputUri: Uri,
        size: Size,
        frameRate: Int,
        bitRate: Int,
        maxDurationMs: Long?,
        maxFileSizeKb: Long?,
        audioEnabled: Boolean,
        onLimitReached: (RecordingStopReason) -> Unit,
    ): MediaRecorder {
        release()
        val mr = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }
        mediaRecorder = mr
        lastUri = outputUri

        if (audioEnabled) {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        }
        mr.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        outputFileDescriptor = context.contentResolver.openFileDescriptor(outputUri, "w")
            ?: throw IOException("No output file descriptor")
        mr.setOutputFile(requireNotNull(outputFileDescriptor).fileDescriptor)
        mr.setVideoEncodingBitRate(bitRate)
        mr.setVideoFrameRate(frameRate)
        mr.setVideoSize(size.width, size.height)
        mr.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        if (audioEnabled) {
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(AUDIO_SAMPLING_RATE)
            mr.setAudioEncodingBitRate(AUDIO_BIT_RATE)
        }
        orientationHint = orientationHintProvider()
        mr.setOrientationHint(orientationHint)
        maxDurationMs?.takeIf { it > 0 }?.let {
            mr.setMaxDuration(it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
        maxFileSizeKb?.takeIf { it > 0 }?.let { mr.setMaxFileSize(it * 1024L) }
        mr.setOnInfoListener { _, what, _ ->
            when (what) {
                MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED ->
                    onLimitReached(RecordingStopReason.MaxDurationReached)

                MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED ->
                    onLimitReached(RecordingStopReason.MaxFileSizeReached)
            }
        }
        mr.prepare()
        return mr
    }

    fun startRecording() {
        mediaRecorder?.start()
    }

    val surface: Surface?
        get() = mediaRecorder?.surface

    fun pauseRecording(): Boolean = runCatching { requireNotNull(mediaRecorder).pause() }.isSuccess

    fun resumeRecording() {
        requireNotNull(mediaRecorder).resume()
    }

    fun stopRecordingAndGetUri(): Uri? {
        return try {
            mediaRecorder?.stop()
            mediaRecorder?.reset()
            lastUri
        } catch (_: Throwable) {
            null
        } finally {
            release()
        }
    }

    fun cancelRecordingAndGetUri(): Uri? {
        val uri = lastUri
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.reset()
        }
        release()
        return uri
    }

    fun release() {
        try {
            mediaRecorder?.release()
        } catch (_: Throwable) {
        }
        try {
            outputFileDescriptor?.close()
        } catch (_: Throwable) {
        }
        outputFileDescriptor = null
        mediaRecorder = null
    }

    private companion object {
        const val AUDIO_SAMPLING_RATE = 44_100
        const val AUDIO_BIT_RATE = 128_000
    }
}
