package org.safaltakiudaan.udaan

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout

/** Audio-only live class. The stream address comes from Firestore (live/current) or from Settings. */
class LiveSection(context: Context) : LinearLayout(context) {
    var onStarted: (() -> Unit)? = null

    private val prefs = AppPrefs(context)
    private val player = AudioPlayer(context)
    private val statusView = context.body("", 20f)
    private val scheduleView = context.body("", 18f)
    private val joinButton = context.bigButton(tr("Join live class", "लाइव कक्षा से जुड़ें")) { toggle() }
    private var streamUrl = ""
    private var canJoin = false
    private var joined = false
    private var detached = false

    init {
        orientation = VERTICAL
        addView(context.heading(tr("Live audio class", "लाइव ऑडियो कक्षा"), 22f))
        addView(statusView)
        addView(scheduleView)
        addView(joinButton, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(
            context.bigButton(tr("Check live status", "लाइव स्थिति जाँचें"), tr("Check live status again", "लाइव स्थिति दोबारा जाँचें")) { refresh() }
        )

        player.onPrepared = {
            setStatus(tr("Connected. You are listening to the live class.", "जुड़ गए। आप लाइव कक्षा सुन रहे हैं।"))
        }
        player.onPlayState = { playing -> if (playing) onStarted?.invoke() }
        player.onCompleted = {
            joined = false
            updateButton()
            setStatus(tr("The live class has ended.", "लाइव कक्षा समाप्त हो गई।"))
        }
        player.onProblem = { message ->
            joined = false
            updateButton()
            setStatus(message)
        }
        updateButton()
        refresh()
    }

    fun stop() {
        if (!joined) return
        player.release()
        joined = false
        updateButton()
        statusView.text = tr("You left the live class.", "आपने लाइव कक्षा छोड़ दी।")
    }

    private fun toggle() {
        when {
            joined -> {
                player.release()
                joined = false
                updateButton()
                setStatus(tr("You left the live class.", "आपने लाइव कक्षा छोड़ दी।"))
            }
            prefs.isGuest -> context.promptLogin(
                tr(
                    "Live classes need a student or teacher login.",
                    "लाइव कक्षाओं के लिए छात्र या शिक्षक लॉगिन चाहिए।"
                )
            )
            canJoin -> {
                joined = true
                updateButton()
                setStatus(tr("Connecting to the live class", "लाइव कक्षा से जुड़ रहे हैं"))
                player.load(streamUrl, 0, true, 1f)
            }
            else -> context.toast(tr("No class is live right now", "अभी कोई कक्षा लाइव नहीं है"))
        }
    }

    private fun refresh() {
        statusView.text = tr("Checking live class status", "लाइव कक्षा की स्थिति जाँच रहे हैं")
        Cloud.fetchLive(context) { info ->
            if (detached) return@fetchLive
            streamUrl = info.streamUrl.ifBlank { prefs.liveUrl }
            val manual = !Cloud.ready(context) && streamUrl.isNotBlank()
            canJoin = (info.isLive || manual) && streamUrl.isNotBlank()
            if (!joined) {
                val name = info.title.ifBlank { tr("audio class", "ऑडियो कक्षा") }
                setStatus(
                    if (canJoin) tr("Live now: $name", "अभी लाइव: $name")
                    else tr("No class is live right now.", "अभी कोई कक्षा लाइव नहीं है।")
                )
            }
            scheduleView.text = if (info.schedule.isNotBlank()) tr("Next class: ${info.schedule}", "अगली कक्षा: ${info.schedule}")
            else tr("No schedule has been announced yet.", "अभी कोई समय-सारणी घोषित नहीं हुई है।")
            updateButton()
        }
    }

    private fun setStatus(text: String) {
        statusView.text = text
        statusView.announceForAccessibility(text)
    }

    private fun updateButton() {
        joinButton.isEnabled = canJoin || joined
        val label = if (joined) tr("Leave live class", "लाइव कक्षा छोड़ें") else tr("Join live class", "लाइव कक्षा से जुड़ें")
        joinButton.text = label
        joinButton.contentDescription = if (!joined && !canJoin) {
            tr("Join live class, not available right now", "लाइव कक्षा से जुड़ें, अभी उपलब्ध नहीं")
        } else {
            label
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        detached = true
        player.release()
    }
}
