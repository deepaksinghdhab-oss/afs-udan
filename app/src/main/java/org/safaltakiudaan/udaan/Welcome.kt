package org.safaltakiudaan.udaan

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Plays a soft three-note chime off the main thread, then calls [done] on the main thread. */
fun playChime(done: () -> Unit = {}) {
    val main = Handler(Looper.getMainLooper())
    Thread {
        try {
            val rate = 22050
            val notes = doubleArrayOf(523.25, 659.25, 783.99)
            val perNote = (rate * 0.35).toInt()
            val samples = ShortArray(perNote * notes.size + rate / 4)
            notes.forEachIndexed { n, freq ->
                for (i in 0 until perNote) {
                    val envelope = (1 - exp(-i / 400.0)) * exp(-i / (rate * 0.12))
                    val value = sin(2 * PI * freq * i / rate) * envelope * 0.22 * Short.MAX_VALUE
                    samples[n * perNote + i] = value.toInt().toShort()
                }
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(samples.size * 1000L / rate + 100)
            track.release()
        } catch (e: Exception) {
        }
        main.post(done)
    }.start()
}
