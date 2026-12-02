package org.safaltakiudaan.udaan

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Owner controls: see who uploaded what, delete any content, and block or unblock users. */
class AdminActivity : AppCompatActivity() {
    private lateinit var prefs: AppPrefs
    private lateinit var classesBox: LinearLayout
    private lateinit var tutorialsBox: LinearLayout
    private lateinit var questionsBox: LinearLayout
    private lateinit var usersBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Admin panel", "एडमिन पैनल")
        prefs = AppPrefs(this)
        if (!prefs.isAdmin) {
            toast(tr("This screen is for the admin only", "यह स्क्रीन केवल एडमिन के लिए है"))
            finish()
            return
        }

        val col = column()
        col.addView(heading(tr("Admin panel", "एडमिन पैनल")))
        if (!Cloud.ready(this)) {
            col.addView(body(tr("Firebase is not connected, so there is nothing to manage.", "Firebase जुड़ा नहीं है, इसलिए प्रबंधन के लिए कुछ नहीं है।")))
        }
        col.addView(bigButton(tr("Refresh all", "सब रीफ़्रेश करें")) { loadAll() })
        classesBox = section(col, tr("Classes and audio tutorials", "कक्षाएँ और ऑडियो ट्यूटोरियल"))
        tutorialsBox = section(col, tr("YouTube tutorials", "YouTube ट्यूटोरियल"))
        questionsBox = section(col, tr("Student questions", "छात्रों के सवाल"))
        usersBox = section(col, tr("Users", "उपयोगकर्ता"))
        setScreen(col)
        loadAll()
    }

    private fun section(col: LinearLayout, name: String): LinearLayout {
        col.addView(heading(name, 20f))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(box)
        return box
    }

    private fun loadAll() {
        loadClasses()
        loadTutorials()
        loadQuestions()
        loadUsers()
    }

    private fun addEntry(box: LinearLayout, info: String, desc: String, actions: List<Pair<String, () -> Unit>>) {
        box.addView(body(info))
        if (actions.isEmpty()) return
        val buttons = actions.map { (label, act) -> bigButton(label, "$label, $desc", true, act) }
        box.addView(row(*buttons.toTypedArray<View>()))
    }

    private fun showNone(box: LinearLayout) {
        box.addView(body(tr("Nothing here yet.", "यहाँ अभी कुछ नहीं है।")))
    }

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(tr("Please confirm", "कृपया पुष्टि करें"))
            .setMessage(message)
            .setPositiveButton(tr("Yes", "हाँ")) { _, _ -> action() }
            .setNegativeButton(tr("Cancel", "रद्द करें"), null)
            .show()
    }

    private fun deleted(ok: Boolean) {
        toast(if (ok) tr("Deleted", "हटा दिया गया") else tr("Could not delete", "हटाया नहीं जा सका"))
    }

    private fun deleteAction(name: String, run: () -> Unit): Pair<String, () -> Unit> =
        tr("Delete", "हटाएँ") to {
            confirm(tr("Delete $name? This cannot be undone.", "$name हटाएँ? इसे वापस नहीं लाया जा सकता।"), run)
        }

    private fun blockAction(uid: String, name: String, label: String): Pair<String, () -> Unit>? {
        if (uid.isBlank() || uid == "local" || uid == Cloud.uid(this)) return null
        return label to {
            confirm(tr("Block $name? They will not be able to post or ask questions.", "$name को ब्लॉक करें? वे पोस्ट या सवाल नहीं कर सकेंगे।")) {
                Cloud.setBlocked(this, uid, true) { ok ->
                    toast(if (ok) tr("Blocked", "ब्लॉक किया गया") else tr("Could not block", "ब्लॉक नहीं हो सका"))
                    loadUsers()
                }
            }
        }
    }

    private fun loadClasses() {
        Cloud.fetchClasses(this, true) { items ->
            if (isFinishing || isDestroyed) return@fetchClasses
            classesBox.removeAllViews()
            if (items.isEmpty()) showNone(classesBox)
            items.forEach { item ->
                val kind = if (item.kind == AudioItem.KIND_TUTORIAL) tr("Audio tutorial", "ऑडियो ट्यूटोरियल") else tr("Class", "कक्षा")
                val visibility = if (item.isPublic) tr("Public", "सार्वजनिक") else tr("Private", "निजी")
                val by = item.teacher.ifBlank { item.ownerUid }
                val actions = mutableListOf(
                    deleteAction(item.title) {
                        Cloud.deleteClass(this, item) { ok ->
                            deleted(ok)
                            loadClasses()
                        }
                    }
                )
                blockAction(item.ownerUid, by, tr("Block uploader", "अपलोड करने वाले को ब्लॉक करें"))?.let { actions += it }
                addEntry(classesBox, "${item.title}\n$kind, $visibility\n${tr("Uploaded by", "अपलोड करने वाला")}: $by", item.title, actions)
            }
        }
    }

    private fun loadTutorials() {
        Cloud.fetchTutorials(this) { items ->
            if (isFinishing || isDestroyed) return@fetchTutorials
            tutorialsBox.removeAllViews()
            if (items.isEmpty()) showNone(tutorialsBox)
            items.forEach { tutorial ->
                val actions = mutableListOf(
                    deleteAction(tutorial.title) {
                        Cloud.deleteTutorial(this, tutorial.id) { ok ->
                            deleted(ok)
                            loadTutorials()
                        }
                    }
                )
                blockAction(tutorial.ownerUid, tutorial.title, tr("Block uploader", "अपलोड करने वाले को ब्लॉक करें"))?.let { actions += it }
                addEntry(tutorialsBox, "${tutorial.title}\n${tutorial.url}", tutorial.title, actions)
            }
        }
    }

    private fun loadQuestions() {
        Cloud.fetchQuestions(this, null) { items ->
            if (isFinishing || isDestroyed) return@fetchQuestions
            questionsBox.removeAllViews()
            if (items.isEmpty()) showNone(questionsBox)
            items.forEach { q ->
                val name = q.studentName.ifBlank { tr("a student", "एक छात्र") }
                val actions = mutableListOf(
                    deleteAction(tr("the question from $name", "$name का सवाल")) {
                        Cloud.deleteQuestion(this, q) { ok ->
                            deleted(ok)
                            loadQuestions()
                        }
                    }
                )
                blockAction(q.studentUid, name, tr("Block student", "छात्र को ब्लॉक करें"))?.let { actions += it }
                addEntry(questionsBox, "$name\n${tr("Class", "कक्षा")}: ${q.classTitle}", name, actions)
            }
        }
    }

    private fun loadUsers() {
        Cloud.fetchUsers(this) { users ->
            if (isFinishing || isDestroyed) return@fetchUsers
            usersBox.removeAllViews()
            if (users.isEmpty()) showNone(usersBox)
            users.forEach { user ->
                val name = user.name.ifBlank { user.email.ifBlank { user.uid } }
                val state = if (user.blocked) tr("Blocked", "ब्लॉक") else tr("Active", "सक्रिय")
                val info = listOf(name, user.email, "${user.role}, $state").filter { it.isNotBlank() }.joinToString("\n")
                val actions = mutableListOf<Pair<String, () -> Unit>>()
                if (user.uid != Cloud.uid(this)) {
                    if (user.blocked) {
                        actions += tr("Unblock", "अनब्लॉक करें") to {
                            Cloud.setBlocked(this, user.uid, false) { ok ->
                                toast(if (ok) tr("Unblocked", "अनब्लॉक किया गया") else tr("Could not unblock", "अनब्लॉक नहीं हो सका"))
                                loadUsers()
                            }
                        }
                    } else {
                        blockAction(user.uid, name, tr("Block", "ब्लॉक करें"))?.let { actions += it }
                    }
                }
                addEntry(usersBox, info, name, actions)
            }
        }
    }
}
