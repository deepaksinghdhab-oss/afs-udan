package org.safaltakiudaan.udaan

import android.content.Context
import android.widget.LinearLayout
import java.io.File

/** A class or audio tutorial: the player, its notes, and the student's "ask a question" voice box. */
class ClassPlayer(context: Context) : LinearLayout(context) {
    var onStarted: (() -> Unit)? = null

    private val prefs = AppPrefs(context)
    private val panel = PlayerPanel(context)
    private val notesView = context.body("", 16f)
    private val askHeading = context.heading(tr("Ask a question", "सवाल पूछें"), 20f)
    private val box = VoiceMessageBox(context, 120_000, tr("Question sent to the teacher", "सवाल शिक्षक को भेज दिया गया")) { file, _, done ->
        sendQuestion(file, done)
    }
    private var item: AudioItem? = null

    init {
        orientation = VERTICAL
        visibility = GONE
        panel.onStarted = { onStarted?.invoke() }
        box.setSendLabel(tr("Send question", "सवाल भेजें"))
        box.beforeRecord = {
            when {
                prefs.isGuest -> {
                    context.promptLogin(
                        tr(
                            "Asking a question needs a student or teacher login.",
                            "सवाल पूछने के लिए छात्र या शिक्षक लॉगिन चाहिए।"
                        )
                    )
                    false
                }
                context.blockedGuard() -> false
                else -> true
            }
        }
        addView(panel)
        addView(notesView)
        addView(askHeading)
        addView(box)
    }

    fun open(newItem: AudioItem, resume: Boolean, previewLimitMs: Int) {
        visibility = VISIBLE
        item = newItem
        notesView.text = if (newItem.notes.isBlank()) "" else tr("Notes: ${newItem.notes}", "नोट्स: ${newItem.notes}")
        notesView.visibility = if (newItem.notes.isBlank()) GONE else VISIBLE
        box.reset()
        panel.previewLimitMs = previewLimitMs
        panel.open(newItem, resume)
    }

    fun pausePlayback() = panel.pausePlayback()

    fun saveProgress() = panel.saveProgress()

    private fun sendQuestion(file: File, done: (Boolean) -> Unit) {
        val current = item ?: return done(false)
        val uid = Cloud.uid(context)
        val question = Question(
            id = "", classId = current.id, classTitle = current.title, teacherUid = current.ownerUid,
            studentUid = uid ?: "local",
            studentName = prefs.displayName.ifBlank { tr("Student", "छात्र") },
            audio = "", createdAt = System.currentTimeMillis()
        )
        if (Cloud.ready(context) && uid != null) {
            Cloud.sendQuestion(context, file, question) { ok, message ->
                if (!ok) context.toast(message)
                done(ok)
            }
            return
        }
        val app = context.applicationContext
        Thread {
            val saved = try {
                val dir = File(app.filesDir, "questions").apply { mkdirs() }
                val id = "q_${System.currentTimeMillis()}"
                val target = File(dir, "$id.m4a")
                file.copyTo(target, overwrite = true)
                question.copy(id = id, audio = target.absolutePath)
            } catch (e: Exception) {
                null
            }
            post {
                if (saved != null) LocalQuestions(prefs).add(saved)
                done(saved != null)
            }
        }.start()
    }
}
