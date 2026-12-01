package org.safaltakiudaan.udaan

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.ScrollView

/** YouTube tutorials. Each one opens in the YouTube app; guests can open only the free ones. */
class TutorialsSection(context: Context) : LinearLayout(context) {
    private val prefs = AppPrefs(context)
    private val list = LinearLayout(context)
    private var remote: List<Tutorial> = emptyList()
    private var detached = false

    init {
        orientation = VERTICAL
        list.orientation = VERTICAL
        addView(ScrollView(context).apply { addView(list) }, LayoutParams(MATCH_PARENT, 0, 1f))
        render()
        reload()
    }

    private fun reload() {
        Cloud.fetchTutorials(context) { items ->
            if (!detached) {
                remote = items
                render()
            }
        }
    }

    private fun open(tutorial: Tutorial) {
        if (prefs.isGuest && !tutorial.free) {
            context.promptLogin(
                tr(
                    "This tutorial needs a student or teacher login. Guests can open free tutorials only.",
                    "इस ट्यूटोरियल के लिए छात्र या शिक्षक लॉगिन चाहिए। अतिथि केवल मुफ़्त ट्यूटोरियल खोल सकते हैं।"
                )
            )
            return
        }
        YouTube.open(context, tutorial.url, tutorial.title)
    }

    private fun render() {
        list.removeAllViews()
        list.addView(
            context.bigButton(tr("Refresh list", "सूची रीफ़्रेश करें"), tr("Refresh tutorial list", "ट्यूटोरियल की सूची रीफ़्रेश करें")) {
                render()
                reload()
            }
        )
        val items = (LocalTutorials(prefs).all() + remote).distinctBy { it.url }
        if (items.isEmpty()) {
            list.addView(
                context.body(
                    tr(
                        "No tutorials yet. Teachers can add YouTube links from the Teacher Dashboard.",
                        "अभी कोई ट्यूटोरियल नहीं है। शिक्षक अपने डैशबोर्ड से YouTube लिंक जोड़ सकते हैं।"
                    )
                )
            )
            return
        }
        val guest = prefs.isGuest
        items.forEach { tutorial ->
            val badge = if (guest) (if (tutorial.free) tr("Free", "मुफ़्त") else tr("Login required", "लॉगिन ज़रूरी")) else ""
            val label = if (badge.isBlank()) tutorial.title else "${tutorial.title}\n$badge"
            val note = if (badge.isBlank()) "" else ". $badge"
            list.addView(
                context.bigButton(
                    label,
                    tr("Open tutorial ${tutorial.title} in YouTube$note", "ट्यूटोरियल ${tutorial.title} को YouTube में खोलें$note")
                ) { open(tutorial) }
            )
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        detached = true
    }
}
