package org.safaltakiudaan.udaan

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.ScrollView

/** Audio tutorials (played in the app) and YouTube tutorials (opened in YouTube). */
class TutorialsSection(context: Context) : LinearLayout(context) {
    var onStarted: (() -> Unit)? = null

    private val prefs = AppPrefs(context)
    private val player = ClassPlayer(context)
    private val list = LinearLayout(context)
    private var remoteAudio: List<AudioItem> = emptyList()
    private var remoteLinks: List<Tutorial> = emptyList()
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

    fun pausePlayback() = player.pausePlayback()

    private fun reload() {
        Cloud.fetchClasses(context, prefs.isAdmin) { items ->
            if (!detached) {
                remoteAudio = items
                render()
            }
        }
        Cloud.fetchTutorials(context) { items ->
            if (!detached) {
                remoteLinks = items
                render()
            }
        }
    }

    private fun loginMessage() = tr(
        "This tutorial needs a student or teacher login. Guests can open free tutorials only.",
        "इस ट्यूटोरियल के लिए छात्र या शिक्षक लॉगिन चाहिए। अतिथि केवल मुफ़्त ट्यूटोरियल खोल सकते हैं।"
    )

    private fun openAudio(item: AudioItem) {
        val guest = prefs.isGuest
        if (guest && !item.free) {
            context.promptLogin(loginMessage())
            return
        }
        player.open(item, true, if (guest) PREVIEW_LIMIT_MS else 0)
    }

    private fun openLink(tutorial: Tutorial) {
        if (prefs.isGuest && !tutorial.free) {
            context.promptLogin(loginMessage())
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
        val guest = prefs.isGuest
        val audio = (LocalLibrary(prefs).all() + remoteAudio)
            .filter { it.kind == AudioItem.KIND_TUTORIAL }
            .distinctBy { it.id }
        val links = (LocalTutorials(prefs).all() + remoteLinks).distinctBy { it.url }

        if (audio.isEmpty() && links.isEmpty()) {
            list.addView(
                context.body(
                    tr(
                        "No tutorials yet. Teachers can post audio tutorials or add YouTube links from the Teacher Dashboard.",
                        "अभी कोई ट्यूटोरियल नहीं है। शिक्षक अपने डैशबोर्ड से ऑडियो ट्यूटोरियल पोस्ट कर सकते हैं या YouTube लिंक जोड़ सकते हैं।"
                    )
                )
            )
            return
        }

        audio.forEach { item ->
            val badge = when {
                guest && item.free -> tr("Free preview", "मुफ़्त प्रीव्यू")
                guest -> tr("Login required", "लॉगिन ज़रूरी")
                !item.isPublic -> tr("Private", "निजी")
                else -> ""
            }
            val label = listOf(item.title, item.teacher, badge).filter { it.isNotBlank() }.joinToString("\n")
            val note = if (badge.isBlank()) "" else ". $badge"
            list.addView(
                context.bigButton(
                    label,
                    tr("Play audio tutorial ${item.title}$note", "ऑडियो ट्यूटोरियल ${item.title} चलाएँ$note")
                ) { openAudio(item) }
            )
        }
        links.forEach { tutorial ->
            val badge = if (guest) (if (tutorial.free) tr("Free", "मुफ़्त") else tr("Login required", "लॉगिन ज़रूरी")) else ""
            val label = if (badge.isBlank()) tutorial.title else "${tutorial.title}\n$badge"
            val note = if (badge.isBlank()) "" else ". $badge"
            list.addView(
                context.bigButton(
                    label,
                    tr("Open tutorial ${tutorial.title} in YouTube$note", "ट्यूटोरियल ${tutorial.title} को YouTube में खोलें$note")
                ) { openLink(tutorial) }
            )
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        detached = true
    }
}
