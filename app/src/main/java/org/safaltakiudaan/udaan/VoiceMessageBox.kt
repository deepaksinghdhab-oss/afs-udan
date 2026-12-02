package org.safaltakiudaan.udaan

import android.content.Context
import android.widget.LinearLayout
import java.io.File

/**
 * Tap to record, tap to stop, then play, discard or send. No press-and-hold, so it works with TalkBack.
 * With [onSend] = null the Send button is hidden and the caller reads [recordedFile] itself.
 */
class VoiceMessageBox(
    context: Context,
    private val maxMs: Int,
    private val sentMessage: String = "",
    private val onSend: ((file: File, ms: Int, done: (Boolean) -> Unit) -> Unit)? = null
) : LinearLayout(context) {
    var beforeRecord: (() -> Boolean)? = null
    var onRecorded: (() -> Unit)? = null

    var recordedFile: File? = null
        private set

    private var recordedMs = 0
    private var sending = false
    private val recorder = VoiceRecorder(context)
    private val player = AudioPlayer(context)

    private val statusView = context.body("", 16f)
    private val recordButton = context.bigButton(tr("Record audio", "ऑडियो रिकॉर्ड करें")) { toggleRecording() }
    private val playButton = context.bigButton(tr("Play recording", "रिकॉर्डिंग चलाएँ")) { togglePreview() }
    private val discardButton = context.bigButton(tr("Discard recording", "रिकॉर्डिंग हटाएँ")) { discard(true) }
    private val sendButton = context.bigButton(tr("Send", "भेजें")) { send() }

    init {
        orientation = VERTICAL
        addView(statusView)
        addView(recordButton)
        addView(playButton)
        addView(discardButton)
        addView(sendButton)

        recorder.onLimit = { stopRecording() }
        player.onPlayState = { playing -> showPlayLabel(playing) }
        player.onCompleted = { showPlayLabel(false) }
        player.onProblem = { message ->
            showPlayLabel(false)
            say(message)
        }
        refresh()
    }

    fun setSendLabel(label: String) {
        sendButton.text = label
        sendButton.contentDescription = label
    }

    private fun say(text: String) {
        statusView.text = text
        statusView.announceForAccessibility(text)
    }

    private fun refresh() {
        val has = recordedFile != null
        val recording = recorder.isRecording
        playButton.visibility = if (has && !recording) VISIBLE else GONE
        discardButton.visibility = if (has && !recording) VISIBLE else GONE
        sendButton.visibility = if (has && !recording && onSend != null) VISIBLE else GONE
        val label = when {
            recording -> tr("Stop recording", "रिकॉर्डिंग रोकें")
            has -> tr("Record again", "दोबारा रिकॉर्ड करें")
            else -> tr("Record audio", "ऑडियो रिकॉर्ड करें")
        }
        recordButton.text = label
        recordButton.contentDescription = label
    }

    private fun toggleRecording() {
        if (recorder.isRecording) {
            stopRecording()
            return
        }
        if (sending) return
        if (beforeRecord?.invoke() == false) return
        val gate = context.findGate()
        if (gate == null) beginRecording() else gate.require(Need.MICROPHONE) { beginRecording() }
    }

    private fun beginRecording() {
        player.release()
        showPlayLabel(false)
        recordedFile?.delete()
        recordedFile = null
        val dir = File(context.cacheDir, "voice").apply { mkdirs() }
        val file = File(dir, "msg_${System.currentTimeMillis()}.m4a")
        if (recorder.start(file, maxMs)) {
            refresh()
            say(tr("Recording started", "रिकॉर्डिंग शुरू हुई"))
        } else {
            refresh()
            say(tr("Could not start recording. Another app may be using the microphone.", "रिकॉर्डिंग शुरू नहीं हो सकी। हो सकता है कोई दूसरा ऐप माइक्रोफ़ोन इस्तेमाल कर रहा हो।"))
        }
    }

    private fun stopRecording() {
        val ms = recorder.stop()
        val file = recorder.file
        if (ms < 0 || file == null) {
            recordedFile = null
            refresh()
            say(tr("The recording failed or was too short. Please try again.", "रिकॉर्डिंग विफल रही या बहुत छोटी थी। कृपया दोबारा कोशिश करें।"))
            return
        }
        recordedFile = file
        recordedMs = ms
        refresh()
        val next = if (onSend != null) tr("You can play, discard or send it.", "आप इसे चला, हटा या भेज सकते हैं।")
        else tr("You can play or discard it.", "आप इसे चला या हटा सकते हैं।")
        say(tr("Recording stopped. ${spokenTime(ms)} recorded. $next", "रिकॉर्डिंग रुकी। ${spokenTime(ms)} रिकॉर्ड हुई। $next"))
        onRecorded?.invoke()
    }

    private fun togglePreview() {
        val file = recordedFile ?: return
        when {
            player.isPlaying -> player.pause()
            player.ready -> player.start()
            else -> player.load(file.absolutePath, 0, true, 1f)
        }
    }

    private fun showPlayLabel(playing: Boolean) {
        val label = if (playing) tr("Pause recording", "रिकॉर्डिंग रोकें") else tr("Play recording", "रिकॉर्डिंग चलाएँ")
        playButton.text = label
        playButton.contentDescription = label
    }

    fun discard(announce: Boolean) {
        player.release()
        showPlayLabel(false)
        recordedFile?.delete()
        recordedFile = null
        refresh()
        if (announce) say(tr("Recording discarded", "रिकॉर्डिंग हटाई गई"))
    }

    /** Clears everything quietly, for example when another class is opened. */
    fun reset() {
        recorder.cancel()
        discard(false)
        statusView.text = ""
    }

    private fun send() {
        val file = recordedFile ?: return
        val handler = onSend ?: return
        if (sending) return
        sending = true
        sendButton.isEnabled = false
        say(tr("Sending, please wait", "भेजा जा रहा है, कृपया प्रतीक्षा करें"))
        handler(file, recordedMs) { ok ->
            sending = false
            sendButton.isEnabled = true
            if (ok) {
                discard(false)
                say(sentMessage)
            } else {
                say(tr("Could not send. Please try again.", "भेजा नहीं जा सका। कृपया दोबारा कोशिश करें।"))
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        recorder.cancel()
        player.release()
    }
}
