package org.safaltakiudaan.udaan

import android.content.Context
import android.media.AudioAttributes
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale

/** Reading voice used by the Document tab. */
interface SpeechEngine {
    var onDone: ((id: String) -> Unit)?
    var onProblem: ((message: String) -> Unit)?
    var onNotice: ((message: String) -> Unit)?
    fun speak(text: String, id: String, locale: Locale, rate: Float)
    fun saveToFile(text: String, file: File, id: String, locale: Locale, rate: Float)

    /** Returns true when the engine can continue from the same place with [resume]. */
    fun pause(): Boolean
    fun resume(): Boolean
    fun stop()
    fun shutdown()
}

/** Voice built into the phone. */
class SystemSpeech(context: Context) : SpeechEngine {
    override var onDone: ((String) -> Unit)? = null
    override var onProblem: ((String) -> Unit)? = null
    override var onNotice: ((String) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) {
            val id = utteranceId ?: return
            main.post { onDone?.invoke(id) }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            main.post { onProblem?.invoke(tr("Speech could not be produced", "आवाज़ नहीं बन सकी")) }
        }
    }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            val engine = tts
            if (ready && engine != null) {
                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                engine.setOnUtteranceProgressListener(listener)
            } else {
                onProblem?.invoke(tr("Text to speech is not available on this device", "इस डिवाइस पर टेक्स्ट-टू-स्पीच उपलब्ध नहीं है"))
            }
        }
    }

    private fun prepare(locale: Locale, rate: Float): TextToSpeech? {
        val engine = tts
        if (!ready || engine == null) {
            onProblem?.invoke(tr("Text to speech is not ready yet", "टेक्स्ट-टू-स्पीच अभी तैयार नहीं है"))
            return null
        }
        val result = try { engine.setLanguage(locale) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            onProblem?.invoke(
                tr(
                    "The ${locale.displayLanguage} voice is not installed. Check Text to speech settings.",
                    "${locale.displayLanguage} आवाज़ इंस्टॉल नहीं है। टेक्स्ट-टू-स्पीच सेटिंग्स देखें।"
                )
            )
            return null
        }
        engine.setSpeechRate(rate)
        return engine
    }

    override fun speak(text: String, id: String, locale: Locale, rate: Float) {
        try {
            prepare(locale, rate)?.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        } catch (e: Exception) {
            onProblem?.invoke(tr("Speech could not be started", "आवाज़ शुरू नहीं हो सकी"))
        }
    }

    override fun saveToFile(text: String, file: File, id: String, locale: Locale, rate: Float) {
        try {
            prepare(locale, rate)?.synthesizeToFile(text, Bundle(), file, id)
        } catch (e: Exception) {
            onProblem?.invoke(tr("Audio could not be created", "ऑडियो नहीं बन सका"))
        }
    }

    override fun pause(): Boolean {
        stop()
        return false
    }

    override fun resume(): Boolean = false

    override fun stop() {
        try { tts?.stop() } catch (e: Exception) { }
    }

    override fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) { }
        tts = null
        ready = false
    }
}

/**
 * Streams spoken audio from an online service, one short piece at a time.
 * The address comes from Settings (default: Google's text to speech endpoint).
 */
class OnlineSpeech(context: Context, private val prefs: AppPrefs) {
    var onDone: ((String) -> Unit)? = null
    var onFailed: (() -> Unit)? = null

    private val player = AudioPlayer(context)
    private var pieces: List<String> = emptyList()
    private var piece = 0
    private var requestId = ""
    private var lang = "en"
    private var speed = 1f
    private var active = false
    private var paused = false

    init {
        player.onPrepared = { if (active && !paused) player.start() }
        player.onCompleted = {
            if (active) {
                piece++
                playPiece()
            }
        }
        player.onProblem = {
            if (active) {
                stop()
                onFailed?.invoke()
            }
        }
    }

    fun speak(text: String, id: String, locale: Locale, rate: Float) {
        stop()
        pieces = split(text)
        piece = 0
        requestId = id
        lang = locale.language
        speed = rate
        active = true
        paused = false
        playPiece()
    }

    fun pause(): Boolean {
        if (!active) return false
        paused = true
        player.pause()
        return true
    }

    fun resume(): Boolean {
        if (!active || !paused) return false
        paused = false
        if (player.ready) player.start()
        return true
    }

    fun stop() {
        active = false
        paused = false
        player.release()
    }

    private fun playPiece() {
        if (!active) return
        val text = pieces.getOrNull(piece)
        if (text == null) {
            active = false
            onDone?.invoke(requestId)
            return
        }
        val url = prefs.onlineTemplate.replace("{lang}", lang).replace("{text}", Uri.encode(text))
        player.load(url, 0, false, speed)
    }

    private fun split(text: String, max: Int = 180): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        fun flush() {
            if (current.isNotBlank()) out += current.toString().trim()
            current.clear()
        }
        for (sentence in text.replace("\r", " ").split(Regex("(?<=[.!?।\\n])"))) {
            var rest = sentence.trim()
            if (rest.isEmpty()) continue
            if (current.isNotEmpty() && current.length + rest.length + 1 > max) flush()
            while (rest.length > max) {
                val cut = rest.lastIndexOf(' ', max).let { if (it > 0) it else max }
                current.append(rest.substring(0, cut))
                flush()
                rest = rest.substring(cut).trim()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(rest)
        }
        flush()
        return out
    }
}

/**
 * Chooses the online voice when allowed and reachable, otherwise the device voice.
 * If the online voice fails it is skipped for two minutes, so the user hears one notice, not one per section.
 */
class SpeechRouter(private val context: Context, private val prefs: AppPrefs) : SpeechEngine {
    override var onDone: ((String) -> Unit)? = null
    override var onProblem: ((String) -> Unit)? = null
    override var onNotice: ((String) -> Unit)? = null

    private class Request(val text: String, val id: String, val locale: Locale, val rate: Float)

    private val device = SystemSpeech(context)
    private val online = OnlineSpeech(context, prefs)
    private var onlineActive = false
    private var blockedUntil = 0L
    private var offlineNoticeGiven = false
    private var last: Request? = null

    init {
        device.onDone = { id -> onDone?.invoke(id) }
        device.onProblem = { message -> onProblem?.invoke(message) }
        online.onDone = { id -> onDone?.invoke(id) }
        online.onFailed = { fallBack() }
    }

    override fun speak(text: String, id: String, locale: Locale, rate: Float) {
        last = Request(text, id, locale, rate)
        if (useOnline()) {
            onlineActive = true
            online.speak(text, id, locale, rate)
        } else {
            onlineActive = false
            device.speak(text, id, locale, rate)
        }
    }

    private fun useOnline(): Boolean {
        if (!prefs.onlineVoice) return false
        if (SystemClock.elapsedRealtime() < blockedUntil) return false
        if (!connected()) {
            if (!offlineNoticeGiven) {
                offlineNoticeGiven = true
                onNotice?.invoke(tr("No internet. Using the device voice.", "इंटरनेट नहीं है। डिवाइस की आवाज़ इस्तेमाल हो रही है।"))
            }
            return false
        }
        offlineNoticeGiven = false
        return true
    }

    private fun connected(): Boolean = try {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: Exception) {
        false
    }

    private fun fallBack() {
        blockedUntil = SystemClock.elapsedRealtime() + 120_000
        onlineActive = false
        onNotice?.invoke(tr("Online voice is unavailable. Using the device voice.", "ऑनलाइन आवाज़ उपलब्ध नहीं है। डिवाइस की आवाज़ इस्तेमाल हो रही है।"))
        val request = last ?: return
        device.speak(request.text, request.id, request.locale, request.rate)
    }

    override fun saveToFile(text: String, file: File, id: String, locale: Locale, rate: Float) =
        device.saveToFile(text, file, id, locale, rate)

    override fun pause(): Boolean = if (onlineActive) online.pause() else device.pause()

    override fun resume(): Boolean = if (onlineActive) online.resume() else false

    override fun stop() {
        online.stop()
        device.stop()
    }

    override fun shutdown() {
        online.stop()
        device.shutdown()
    }
}
