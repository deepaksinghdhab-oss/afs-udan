package org.safaltakiudaan.udaan

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import java.io.File

/** Small AAC voice recorder: mono, 48 kbps, so a minute of speech is about 360 KB. */
class VoiceRecorder(private val context: Context) {
    var onLimit: (() -> Unit)? = null

    private var recorder: MediaRecorder? = null
    private var startedAt = 0L

    var file: File? = null
        private set

    val isRecording: Boolean get() = recorder != null

    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()

    fun start(target: File, maxMs: Int): Boolean {
        cancel()
        val r = newRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(32000)
            r.setAudioEncodingBitRate(48000)
            r.setMaxDuration(maxMs)
            r.setOutputFile(target.absolutePath)
            r.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) onLimit?.invoke()
            }
            r.prepare()
            r.start()
            recorder = r
            file = target
            startedAt = SystemClock.elapsedRealtime()
            true
        } catch (e: Exception) {
            runCatching { r.release() }
            target.delete()
            false
        }
    }

    /** Returns the recorded length in milliseconds, or -1 when nothing usable was recorded. */
    fun stop(): Int {
        val r = recorder ?: return -1
        recorder = null
        val length = (SystemClock.elapsedRealtime() - startedAt).toInt()
        val stopped = try {
            r.stop()
            true
        } catch (e: RuntimeException) {
            false
        }
        runCatching { r.release() }
        if (!stopped) {
            file?.delete()
            return -1
        }
        return length
    }

    fun cancel() {
        if (recorder != null) {
            stop()
            file?.delete()
        }
    }
}
