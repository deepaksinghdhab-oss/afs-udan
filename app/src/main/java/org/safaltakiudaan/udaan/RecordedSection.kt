package org.safaltakiudaan.udaan

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.ScrollView

class RecordedSection(context: Context) : LinearLayout(context) {
    var onStarted: (() -> Unit)? = null

    private val prefs = AppPrefs(context)
    private val player = ClassPlayer(context)
    private val list = LinearLayout(context)
    private var remote: List<AudioItem> = emptyList()
    private var detached = false

    init {
        orientation = VERTICAL
        list.orientation = VERTICAL
        player.onStarted = { onStarted?.invoke() }
        val column = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(player)
            addView(list)
        }
        addView(ScrollView(context).apply { addView(column) }, LayoutParams(MATCH_PARENT, 0, 1f))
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
        player.open(item, resume, if (guest) PREVIEW_LIMIT_MS else 0)
    }

    fun pausePlayback() = player.pausePlayback()

    fun saveProgress() = player.saveProgress()

    private fun reload() {
        Cloud.fetchClasses(context, prefs.isAdmin) { items ->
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
        val items = (LocalLibrary(prefs).all() + remote)
            .filter { it.kind == AudioItem.KIND_CLASS }
            .distinctBy { it.id }
        if (items.isEmpty()) {
            list.addView(
                context.body(
                    tr(
                        "No recorded classes yet. Teachers can post audio from the Teacher Dashboard.",
                        "अभी कोई रिकॉर्डेड कक्षा नहीं है। शिक्षक अपने डैशबोर्ड से ऑडियो पोस्ट कर सकते हैं।"
                    )
                )
            )
            return
        }
        val guest = prefs.isGuest
        items.forEach { item ->
            val badge = when {
                guest && item.free -> tr("Free preview", "मुफ़्त प्रीव्यू")
                guest -> tr("Login required", "लॉगिन ज़रूरी")
                !item.isPublic -> tr("Private", "निजी")
                else -> ""
            }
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
