package org.safaltakiudaan.udaan

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView

class RecordedSection(context: Context) : LinearLayout(context) {
    var onStarted: (() -> Unit)? = null

    private val prefs = AppPrefs(context)
    private val panel = PlayerPanel(context)
    private val list = LinearLayout(context)
    private var remote: List<AudioItem> = emptyList()
    private var detached = false

    init {
        orientation = VERTICAL
        panel.visibility = GONE
        panel.onStarted = { onStarted?.invoke() }
        list.orientation = VERTICAL
        addView(panel, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(ScrollView(context).apply { addView(list) }, LayoutParams(MATCH_PARENT, 0, 1f))
        render()
        reload()
    }

    /** Guests can play only free classes, and only for a short preview. */
    fun open(item: AudioItem, resume: Boolean = true) {
        val guest = prefs.isGuest
        if (guest && !item.free) {
            context.promptLogin(
                tr(
                    "This class needs a student or teacher login. Guests can preview free classes only.",
                    "इस कक्षा के लिए छात्र या शिक्षक लॉगिन चाहिए। अतिथि केवल मुफ़्त कक्षाओं का प्रीव्यू देख सकते हैं।"
                )
            )
            return
        }
        panel.previewLimitMs = if (guest) PREVIEW_LIMIT_MS else 0
        panel.visibility = VISIBLE
        panel.open(item, resume)
    }

    fun pausePlayback() = panel.pausePlayback()

    fun saveProgress() = panel.saveProgress()

    private fun reload() {
        Cloud.fetchClasses(context) { items ->
            if (!detached) {
                remote = items
                render()
            }
        }
    }

    private fun render() {
        list.removeAllViews()
        list.addView(
            context.bigButton(tr("Refresh list", "सूची रीफ़्रेश करें"), tr("Refresh recorded class list", "रिकॉर्डेड कक्षाओं की सूची रीफ़्रेश करें")) {
                render()
                reload()
            }
        )
        val items = (LocalLibrary(prefs).all() + remote).distinctBy { it.id }
        if (items.isEmpty()) {
            list.addView(
                context.body(
                    tr(
                        "No recorded classes yet. Teachers can add audio from the Teacher Dashboard.",
                        "अभी कोई रिकॉर्डेड कक्षा नहीं है। शिक्षक अपने डैशबोर्ड से ऑडियो जोड़ सकते हैं।"
                    )
                )
            )
            return
        }
        val guest = prefs.isGuest
        items.forEach { item ->
            val badge = if (guest) (if (item.free) tr("Free preview", "मुफ़्त प्रीव्यू") else tr("Login required", "लॉगिन ज़रूरी")) else ""
            val label = listOf(item.title, item.teacher, badge).filter { it.isNotBlank() }.joinToString("\n")
            val by = if (item.teacher.isBlank()) "" else tr(", by ${item.teacher}", ", शिक्षक ${item.teacher}")
            val note = if (badge.isBlank()) "" else ". $badge"
            list.addView(
                context.bigButton(label, tr("Play ${item.title}$by$note", "${item.title} चलाएँ$by$note")) { open(item) }
            )
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        detached = true
    }
}
