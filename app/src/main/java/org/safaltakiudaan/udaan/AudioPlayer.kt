package org.safaltakiudaan.udaan

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager

private const val USER_AGENT = "Mozilla/5.0 (Linux; Android) AFSUdaan/1.2"

/** MediaPlayer wrapper. Every call is guarded, so fast taps or a bad file cannot crash the app. */
class AudioPlayer(private val context: Context) {
    var onPrepared: ((durationMs: Int) -> Unit)? = null
    var onPlayState: ((playing: Boolean) -> Unit)? = null
    var onCompleted: (() -> Unit)? = null
    var onProblem: ((message: String) -> Unit)? = null

    private var player: MediaPlayer? = null
    private var prepared = false
    private var speed = 1f

    val ready: Boolean get() = prepared

    val isPlaying: Boolean
        get() = prepared && (guard { player?.isPlaying } ?: false)

    val duration: Int
        get() = if (prepared) (guard { player?.duration } ?: 0).coerceAtLeast(0) else 0

    val position: Int
        get() = if (prepared) (guard { player?.currentPosition } ?: 0).coerceAtLeast(0) else 0

    private inline fun <T> guard(block: () -> T): T? = try {
        block()
    } catch (e: Exception) {
        null
    }

    fun load(source: String, startMs: Int, autoPlay: Boolean, playbackSpeed: Float) {
        release()
        speed = playbackSpeed.coerceIn(0.5f, 2f)
        if (source.isBlank()) {
            onProblem?.invoke(tr("This class has no audio file", "इस कक्षा में ऑडियो फ़ाइल नहीं है"))
            return
        }
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            guard { mp.setWakeMode(context.applicationContext, PowerManager.PARTIAL_WAKE_LOCK) }
            if (source.startsWith("http")) {
                mp.setDataSource(context.applicationContext, Uri.parse(source), mapOf("User-Agent" to USER_AGENT))
            } else {
                mp.setDataSource(source)
            }
            mp.setOnPreparedListener {
                if (player !== mp) return@setOnPreparedListener
                prepared = true
                if (startMs > 0) guard { mp.seekTo(startMs.coerceAtMost(mp.duration)) }
                onPrepared?.invoke(duration)
                if (autoPlay) start()
            }
            mp.setOnCompletionListener {
                if (player === mp) {
                    onPlayState?.invoke(false)
                    onCompleted?.invoke()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (player === mp) {
                    release()
                    onProblem?.invoke(tr("This audio could not be played", "यह ऑडियो नहीं चल सका"))
                }
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            release()
            onProblem?.invoke(tr("This audio could not be opened", "यह ऑडियो नहीं खुल सका"))
        }
    }

    fun start() {
        val mp = player ?: return
        if (!prepared) return
        guard {
            mp.start()
            mp.playbackParams = mp.playbackParams.setSpeed(speed)
        }
        onPlayState?.invoke(isPlaying)
    }

    fun pause() {
        val mp = player ?: return
        if (!prepared) return
        guard { if (mp.isPlaying) mp.pause() }
        onPlayState?.invoke(false)
    }

    fun toggle() {
        if (isPlaying) pause() else start()
    }

    fun seekTo(ms: Int) {
        val mp = player ?: return
        if (!prepared) return
        guard { mp.seekTo(ms.coerceIn(0, duration)) }
    }

    fun setSpeed(value: Float) {
        speed = value.coerceIn(0.5f, 2f)
        val mp = player ?: return
        if (isPlaying) guard { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
    }

    fun release() {
        val mp = player
        player = null
        prepared = false
        guard { mp?.release() }
    }
}

fun spokenTime(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    val parts = mutableListOf<String>()
    if (h > 0) parts += "$h ${if (h == 1) tr("hour", "घंटा") else tr("hours", "घंटे")}"
    if (m > 0) parts += "$m ${if (m == 1) tr("minute", "मिनट") else tr("minutes", "मिनट")}"
    if (s > 0 || parts.isEmpty()) parts += "$s ${if (s == 1) tr("second", "सेकंड") else tr("seconds", "सेकंड")}"
    return parts.joinToString(" ")
}

fun clock(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
