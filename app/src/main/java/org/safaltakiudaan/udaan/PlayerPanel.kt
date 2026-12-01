package org.safaltakiudaan.udaan

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.SeekBar
import androidx.core.view.ViewCompat

class PlayerPanel(context: Context) : LinearLayout(context) {
    var onStarted: (() -> Unit)? = null

    /** Guests may listen only this far into a free class. Zero means no limit. */
    var previewLimitMs = 0

    private val prefs = AppPrefs(context)
    private val player = AudioPlayer(context)
    private val handler = Handler(Looper.getMainLooper())
    private var item: AudioItem? = null
    private var durationMs = 0
    private var dragging = false
    private var ticking = false

    private val titleView = context.body("", 20f).apply { setTypeface(typeface, Typeface.BOLD) }
    private val playButton = context.bigButton(tr("Play", "चलाएँ"), tr("Play audio", "ऑडियो चलाएँ")) { togglePlay() }
    private val seekBar = SeekBar(context)
    private val timeView = context.body("0:00 / 0:00", 16f)
    private val rateView = context.body("", 16f).apply { gravity = Gravity.CENTER }

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            if (ticking) handler.postDelayed(this, 1000)
        }
    }

    init {
        orientation = VERTICAL
        seekBar.contentDescription = tr("Audio position", "ऑडियो की स्थिति")
        seekBar.isEnabled = false
        seekBar.layoutParams = LayoutParams(MATCH_PARENT, context.dp(56)).apply {
            setMargins(context.dp(8), 0, context.dp(8), 0)
        }
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val target = capped(progress * 1000)
                if (target != progress * 1000) seekBar.progress = target / 1000
                showPosition(target, true)
                if (!dragging) player.seekTo(target)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) {
                dragging = true
            }

            override fun onStopTrackingTouch(bar: SeekBar?) {
                dragging = false
                player.seekTo(capped(seekBar.progress * 1000))
            }
        })

        player.onPrepared = { ms ->
            durationMs = ms
            seekBar.max = (ms / 1000).coerceAtLeast(1)
            seekBar.isEnabled = true
            refresh()
        }
        player.onPlayState = { playing ->
            setPlaying(playing)
            if (playing) {
                startTicker()
                onStarted?.invoke()
            } else {
                stopTicker()
                saveProgress()
            }
        }
        player.onCompleted = {
            item?.let { prefs.savePosition(it.id, 0) }
            seekBar.progress = 0
            showPosition(0, true)
            announceForAccessibility(tr("Class finished", "कक्षा पूरी हुई"))
        }
        player.onProblem = { message ->
            setPlaying(false)
            stopTicker()
            context.toast(message)
        }

        addView(titleView)
        addView(playButton)
        addView(seekBar)
        addView(timeView)
        addView(
            context.row(
                context.bigButton(tr("Slower", "धीमा"), tr("Slower playback", "प्लेबैक धीमा करें"), true) { changeRate(-0.25f) },
                rateView.also { it.layoutParams = LayoutParams(0, MATCH_PARENT, 1f) },
                context.bigButton(tr("Faster", "तेज़"), tr("Faster playback", "प्लेबैक तेज़ करें"), true) { changeRate(0.25f) }
            ), LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        )
        updateRate()
    }

    fun open(newItem: AudioItem, resume: Boolean) {
        saveProgress()
        item = newItem
        val saved = if (resume) prefs.position(newItem.id) else 0
        val start = if (previewLimitMs in 1..saved) 0 else saved
        titleView.text = newItem.title
        durationMs = 0
        seekBar.progress = 0
        seekBar.isEnabled = false
        showPosition(start, true)
        prefs.lastItem = newItem
        updateRate()
        player.load(newItem.source, start, true, prefs.playbackRate)
        val message = if (start >= 1000) {
            tr("Resuming ${newItem.title} from ${spokenTime(start)}", "${newItem.title} को ${spokenTime(start)} से फिर शुरू कर रहे हैं")
        } else {
            tr("Playing ${newItem.title}", "${newItem.title} चल रही है")
        }
        post { announceForAccessibility(message) }
    }

    fun pausePlayback() = player.pause()

    fun saveProgress() {
        val current = item ?: return
        if (!player.ready) return
        val pos = player.position
        prefs.savePosition(current.id, if (durationMs > 0 && pos >= durationMs - 1500) 0 else pos)
    }

    private fun capped(ms: Int) = if (previewLimitMs > 0) ms.coerceAtMost(previewLimitMs) else ms

    private fun previewEnded() {
        context.promptLogin(
            tr(
                "The free preview has ended. Log in as a student or teacher to keep listening.",
                "मुफ़्त प्रीव्यू समाप्त हुआ। सुनना जारी रखने के लिए छात्र या शिक्षक के रूप में लॉगिन करें।"
            )
        )
    }

    private fun togglePlay() {
        if (previewLimitMs > 0 && !player.isPlaying && player.position >= previewLimitMs) {
            previewEnded()
            return
        }
        player.toggle()
    }

    private fun changeRate(delta: Float) {
        val rate = (prefs.playbackRate + delta).coerceIn(0.5f, 2.0f)
        prefs.playbackRate = rate
        player.setSpeed(rate)
        updateRate()
        announceForAccessibility(tr("Speed ${speedSpoken(rate)}", "गति ${speedSpoken(rate)}"))
    }

    private fun updateRate() {
        val rate = prefs.playbackRate
        rateView.text = speedText(rate)
        rateView.contentDescription = tr("Playback speed ${speedSpoken(rate)}", "प्लेबैक गति ${speedSpoken(rate)}")
    }

    private fun setPlaying(playing: Boolean) {
        playButton.text = if (playing) tr("Pause", "रोकें") else tr("Play", "चलाएँ")
        playButton.contentDescription = if (playing) tr("Pause audio", "ऑडियो रोकें") else tr("Play audio", "ऑडियो चलाएँ")
    }

    private fun startTicker() {
        if (ticking) return
        ticking = true
        handler.postDelayed(ticker, 1000)
    }

    private fun stopTicker() {
        ticking = false
        handler.removeCallbacks(ticker)
    }

    private fun refresh() {
        val pos = player.position
        if (previewLimitMs > 0 && pos >= previewLimitMs && player.isPlaying) {
            player.pause()
            previewEnded()
            return
        }
        if (!dragging) seekBar.progress = pos / 1000
        showPosition(pos, !seekBar.isAccessibilityFocused)
        if (player.isPlaying) item?.let { prefs.savePosition(it.id, pos) }
    }

    private fun showPosition(ms: Int, describe: Boolean) {
        timeView.text = "${clock(ms)} / ${clock(durationMs)}"
        timeView.contentDescription = tr(
            "${spokenTime(ms)} of ${spokenTime(durationMs)}",
            "${spokenTime(durationMs)} में से ${spokenTime(ms)}"
        )
        if (describe && durationMs > 0) {
            val percent = (ms * 100L / durationMs).toInt().coerceIn(0, 100)
            ViewCompat.setStateDescription(
                seekBar,
                tr(
                    "${spokenTime(ms)} of ${spokenTime(durationMs)}, $percent percent",
                    "${spokenTime(durationMs)} में से ${spokenTime(ms)}, $percent प्रतिशत"
                )
            )
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopTicker()
        saveProgress()
        player.release()
    }
}
