package org.safaltakiudaan.udaan

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.View
import android.webkit.MimeTypeMap
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Teachers (and the admin) record or pick audio, post it, and listen to student questions. */
class TeacherActivity : AppCompatActivity(), HasGate {
    override val gate = PermissionGate(this)

    private lateinit var prefs: AppPrefs
    private val questionPlayer = AudioPlayer(this)

    private var subjectField: EditText? = null
    private var chapterField: EditText? = null
    private var notesField: EditText? = null
    private var typeGroup: RadioGroup? = null
    private var visibilityGroup: RadioGroup? = null
    private var voiceBox: VoiceMessageBox? = null
    private var audioInfo: TextView? = null
    private var statusView: TextView? = null
    private var postButton: Button? = null
    private var questionsBox: LinearLayout? = null

    private var picked: Uri? = null
    private var posting = false
    private var pickerOpen = false
    private var classFree = false
    private var lastAnnounced = -1
    private var playingId: String? = null
    private var playingButton: Button? = null

    private val audioPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickerOpen = false
        if (uri != null) onPicked(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Teacher", "शिक्षक")
        prefs = AppPrefs(this)
        if (prefs.role != "teacher" && !prefs.isAdmin) {
            startActivity(Intent(this, AuthActivity::class.java).putExtra("role", "teacher"))
            finish()
            return
        }
        questionPlayer.onCompleted = { playingButton?.let { setPlayLabel(it, false) } }
        questionPlayer.onProblem = { message ->
            playingButton?.let { setPlayLabel(it, false) }
            toast(message)
        }
        if (prefs.teacherName.isBlank() && !prefs.isAdmin) form() else dashboard()
    }

    override fun onDestroy() {
        questionPlayer.release()
        super.onDestroy()
    }

    private fun posterName(): String =
        prefs.teacherName.ifBlank { prefs.displayName.ifBlank { tr("Admin", "एडमिन") } }

    // ---- Teacher details form ------------------------------------------------------------

    private fun form() {
        val col = column()
        col.addView(heading(tr("Teacher details", "शिक्षक का विवरण")))
        val name = field(tr("Full name", "पूरा नाम"))
        val username = field(tr("Username", "यूज़रनेम"))
        val subject = field(tr("Subject", "विषय"))
        col.addView(name)
        col.addView(username)
        col.addView(subject)

        col.addView(body(tr("Experience", "अनुभव")))
        val experience = radioGroup(tr("Experienced", "अनुभवी"), tr("Fresher", "फ्रेशर"), preselect = false)
        col.addView(experience)
        col.addView(body(tr("Gender", "लिंग")))
        val gender = radioGroup(tr("Male", "पुरुष"), tr("Female", "महिला"), tr("Other", "अन्य"), preselect = false)
        col.addView(gender)

        col.addView(
            bigButton(tr("Save and continue", "सहेजें और आगे बढ़ें"), tr("Save teacher details and continue", "शिक्षक का विवरण सहेजें और आगे बढ़ें")) {
                saveForm(name, username, subject, checkedIndex(experience), checkedIndex(gender))
            }
        )
        setScreen(col)
    }

    private fun saveForm(name: EditText, username: EditText, subject: EditText, expIndex: Int, genderIndex: Int) {
        val fullName = name.text.toString().trim()
        val user = username.text.toString().trim()
        val topic = subject.text.toString().trim()
        when {
            fullName.isEmpty() -> name.error = tr("Enter your full name", "अपना पूरा नाम लिखें")
            user.isEmpty() -> username.error = tr("Enter a username", "यूज़रनेम लिखें")
            topic.isEmpty() -> subject.error = tr("Enter your subject", "अपना विषय लिखें")
            expIndex < 0 -> toast(tr("Please choose Experienced or Fresher", "कृपया अनुभवी या फ्रेशर चुनें"))
            genderIndex < 0 -> toast(tr("Please choose your gender", "कृपया अपना लिंग चुनें"))
            else -> {
                prefs.teacherName = fullName
                prefs.teacherSubject = topic
                prefs.displayName = fullName
                Cloud.uid(this)?.let { uid ->
                    Cloud.saveTeacher(
                        this, uid,
                        mapOf(
                            "fullName" to fullName, "username" to user, "subject" to topic,
                            "experience" to listOf("Experienced", "Fresher")[expIndex],
                            "gender" to listOf("Male", "Female", "Other")[genderIndex]
                        )
                    )
                    Cloud.saveUserProfile(this, "teacher", fullName)
                }
                dashboard()
            }
        }
    }

    private fun radioGroup(vararg options: String, preselect: Boolean = true): RadioGroup = RadioGroup(this).apply {
        setPadding(dp(16), 0, dp(16), 0)
        options.forEach { label ->
            addView(RadioButton(context).apply {
                id = View.generateViewId()
                text = label
                textSize = 20f
                minHeight = dp(64)
            })
        }
        if (preselect) check(getChildAt(0).id)
    }

    private fun checkedIndex(group: RadioGroup?): Int {
        if (group == null) return -1
        val id = group.checkedRadioButtonId
        return if (id == -1) -1 else group.indexOfChild(group.findViewById<View>(id))
    }

    private fun checkBox(label: String, onChange: (Boolean) -> Unit): CheckBox = CheckBox(this).apply {
        text = label
        textSize = 18f
        minHeight = dp(64)
        setPadding(dp(16), 0, dp(16), 0)
        setOnCheckedChangeListener { _, checked -> onChange(checked) }
    }

    // ---- Dashboard -----------------------------------------------------------------------

    private fun dashboard() {
        val col = column()
        col.addView(heading(tr("Teacher Dashboard", "शिक्षक डैशबोर्ड")))
        col.addView(body("${posterName()}\n${tr("Subject", "विषय")}: ${prefs.teacherSubject}"))

        col.addView(heading(tr("New post", "नई पोस्ट"), 20f))
        col.addView(body(tr("What are you posting?", "आप क्या पोस्ट कर रहे हैं?")))
        val type = radioGroup(tr("Class", "कक्षा"), tr("Audio tutorial", "ऑडियो ट्यूटोरियल"))
        typeGroup = type
        col.addView(type)

        col.addView(heading(tr("Audio", "ऑडियो"), 18f))
        val info = body(tr("No audio chosen yet. Record audio or choose a file.", "अभी कोई ऑडियो नहीं चुना। ऑडियो रिकॉर्ड करें या फ़ाइल चुनें।"))
        audioInfo = info
        val box = VoiceMessageBox(this, 30 * 60 * 1000)
        box.beforeRecord = { !blockedGuard() }
        box.onRecorded = {
            picked = null
            info.text = tr("Recording ready to post.", "रिकॉर्डिंग पोस्ट के लिए तैयार है।")
        }
        voiceBox = box
        col.addView(box)
        col.addView(
            bigButton(tr("Choose audio file", "ऑडियो फ़ाइल चुनें"), tr("Choose an audio file from the phone", "फ़ोन से ऑडियो फ़ाइल चुनें")) { chooseAudio() }
        )
        col.addView(info)

        val subject = field(tr("Subject", "विषय"))
        val chapter = field(tr("Chapter, for example Chapter 1", "अध्याय, जैसे अध्याय 1"))
        val notes = field(tr("Short notes or description", "छोटे नोट्स या विवरण"), multiline = true)
        subjectField = subject
        chapterField = chapter
        notesField = notes
        col.addView(subject)
        col.addView(chapter)
        col.addView(notes)

        col.addView(body(tr("Visibility", "दृश्यता")))
        val visibility = radioGroup(
            tr("Public, visible to all students", "सार्वजनिक, सभी छात्रों को दिखेगी"),
            tr("Private, visible only to me", "निजी, केवल मुझे दिखेगी")
        )
        visibilityGroup = visibility
        col.addView(visibility)
        col.addView(checkBox(tr("Free for guests (3 minute preview)", "अतिथियों के लिए मुफ़्त (3 मिनट का प्रीव्यू)")) { classFree = it })

        val postBtn = bigButton(tr("Post", "पोस्ट करें"), tr("Post this audio", "यह ऑडियो पोस्ट करें")) { post() }
        postButton = postBtn
        col.addView(postBtn)
        val status = body("")
        statusView = status
        col.addView(status)

        col.addView(heading(tr("Add YouTube tutorial", "YouTube ट्यूटोरियल जोड़ें"), 20f))
        val tutorialTitle = field(tr("Tutorial title", "ट्यूटोरियल का शीर्षक"))
        val tutorialLink = field(tr("YouTube link", "YouTube लिंक"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        var tutorialFree = false
        col.addView(tutorialTitle)
        col.addView(tutorialLink)
        col.addView(checkBox(tr("Free for guests", "अतिथियों के लिए मुफ़्त")) { tutorialFree = it })
        col.addView(
            bigButton(tr("Add tutorial", "ट्यूटोरियल जोड़ें"), tr("Add this YouTube tutorial", "यह YouTube ट्यूटोरियल जोड़ें")) {
                addTutorial(tutorialTitle, tutorialLink, tutorialFree)
            }
        )

        col.addView(heading(tr("Student questions", "छात्रों के सवाल"), 20f))
        col.addView(bigButton(tr("Refresh questions", "सवाल रीफ़्रेश करें")) { loadQuestions() })
        val questions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        questionsBox = questions
        col.addView(questions)

        col.addView(
            bigButton(tr("Open the app", "ऐप खोलें"), tr("Go to the main app", "मुख्य ऐप पर जाएँ")) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
        )
        setScreen(col)
        loadQuestions()
    }

    private fun setStatus(text: String, announce: Boolean = false) {
        statusView?.text = text
        if (announce) statusView?.announceForAccessibility(text)
    }

    // ---- Choosing audio ------------------------------------------------------------------

    private fun chooseAudio() {
        if (pickerOpen) return
        val start: () -> Unit = {
            pickerOpen = true
            try {
                audioPicker.launch(arrayOf("audio/*"))
            } catch (e: ActivityNotFoundException) {
                pickerOpen = false
                toast(tr("No file picker is available", "कोई फ़ाइल चुनने वाला ऐप उपलब्ध नहीं है"))
            }
        }
        gate.require(Need.STORAGE, start)
    }

    private fun onPicked(uri: Uri) {
        picked = uri
        voiceBox?.reset()
        val name = fileName(uri)
        val text = tr("Audio file chosen: $name", "ऑडियो फ़ाइल चुनी गई: $name")
        audioInfo?.text = text
        audioInfo?.announceForAccessibility(text)
    }

    private fun fileName(uri: Uri): String = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment ?: tr("audio", "ऑडियो")
    } catch (e: Exception) {
        uri.lastPathSegment ?: tr("audio", "ऑडियो")
    }

    // ---- Posting -------------------------------------------------------------------------

    private fun post() {
        if (posting) return
        if (blockedGuard()) return
        val subject = subjectField?.text?.toString()?.trim().orEmpty()
        val chapter = chapterField?.text?.toString()?.trim().orEmpty()
        val notes = notesField?.text?.toString()?.trim().orEmpty()
        if (subject.isEmpty()) {
            subjectField?.error = tr("Enter the subject", "विषय लिखें")
            return
        }
        if (chapter.isEmpty()) {
            chapterField?.error = tr("Enter the chapter, for example Chapter 1", "अध्याय लिखें, जैसे अध्याय 1")
            return
        }
        val recorded = voiceBox?.recordedFile
        val chosen = picked
        val source: Uri = when {
            recorded != null -> Uri.fromFile(recorded)
            chosen != null -> chosen
            else -> {
                toast(tr("Record audio or choose an audio file first", "पहले ऑडियो रिकॉर्ड करें या ऑडियो फ़ाइल चुनें"))
                return
            }
        }
        val isTutorial = checkedIndex(typeGroup) == 1
        val isPublic = checkedIndex(visibilityGroup) != 1
        val item = AudioPost(
            title = "$subject, $chapter", subject = subject, chapter = chapter, notes = notes,
            isPublic = isPublic, free = classFree && isPublic,
            kind = if (isTutorial) AudioItem.KIND_TUTORIAL else AudioItem.KIND_CLASS,
            teacher = posterName()
        )

        val onDone: (Boolean, String) -> Unit = { ok, message ->
            posting = false
            postButton?.isEnabled = true
            if (ok) {
                clearForm()
                val where = if (isTutorial) tr("Tutorials", "ट्यूटोरियल") else tr("Recorded classes", "रिकॉर्डेड कक्षाएँ")
                val who = if (isPublic) tr("Students can now find it under $where.", "छात्र इसे अब $where में पा सकते हैं।")
                else tr("It is private, so only you can see it.", "यह निजी है, इसलिए केवल आप इसे देख सकते हैं।")
                setStatus(tr("Posted. $who", "पोस्ट हो गई। $who"), true)
            } else {
                setStatus(tr("Post failed. $message", "पोस्ट विफल रही। $message"), true)
            }
        }

        posting = true
        postButton?.isEnabled = false
        lastAnnounced = -1
        setStatus(tr("Posting, please wait", "पोस्ट हो रही है, कृपया प्रतीक्षा करें"), true)
        if (!Cloud.ready(this)) {
            saveLocally(source, item, onDone)
            return
        }
        Cloud.uploadClass(
            this, source, item,
            { percent ->
                val announce = percent % 25 == 0 && percent != lastAnnounced
                if (announce) lastAnnounced = percent
                setStatus(tr("Uploading $percent percent", "$percent प्रतिशत अपलोड हुआ"), announce)
            },
            onDone
        )
    }

    private fun clearForm() {
        subjectField?.text?.clear()
        chapterField?.text?.clear()
        notesField?.text?.clear()
        voiceBox?.discard(false)
        picked = null
        audioInfo?.text = tr("No audio chosen yet. Record audio or choose a file.", "अभी कोई ऑडियो नहीं चुना। ऑडियो रिकॉर्ड करें या फ़ाइल चुनें।")
    }

    private fun saveLocally(source: Uri, post: AudioPost, done: (Boolean, String) -> Unit) {
        val app = applicationContext
        Thread {
            val saved: AudioItem? = try {
                val mime = app.contentResolver.getType(source)
                val ext = if (source.scheme == "file") source.lastPathSegment?.substringAfterLast('.', "m4a") ?: "m4a"
                else MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "mp3"
                val dir = File(app.filesDir, "audio").apply { mkdirs() }
                val target = File(dir, "class_${System.currentTimeMillis()}.$ext")
                val copied = app.contentResolver.openInputStream(source)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                    true
                } ?: false
                if (copied) {
                    AudioItem(
                        id = "local_${target.name}", title = post.title, teacher = post.teacher, source = target.absolutePath,
                        free = post.free, subject = post.subject, chapter = post.chapter, notes = post.notes,
                        isPublic = post.isPublic, ownerUid = "local", kind = post.kind, createdAt = System.currentTimeMillis()
                    )
                } else {
                    null
                }
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (saved != null) {
                    LocalLibrary(prefs).add(saved)
                    done(true, "")
                } else {
                    done(false, tr("Could not save this audio file", "यह ऑडियो फ़ाइल सहेजी नहीं जा सकी"))
                }
            }
        }.start()
    }

    private fun addTutorial(title: EditText, link: EditText, free: Boolean) {
        if (blockedGuard()) return
        val name = title.text.toString().trim()
        val url = link.text.toString().trim()
        when {
            name.isEmpty() -> title.error = tr("Enter a tutorial title", "ट्यूटोरियल का शीर्षक लिखें")
            !YouTube.isYouTubeLink(url) -> link.error = tr("Enter a valid YouTube link", "सही YouTube लिंक लिखें")
            else -> {
                val tutorial = Tutorial("local_${System.currentTimeMillis()}", name, url, free, Cloud.uid(this) ?: "local")
                LocalTutorials(prefs).add(tutorial)
                Cloud.saveTutorial(this, tutorial)
                title.text.clear()
                link.text.clear()
                setStatus(tr("Tutorial added", "ट्यूटोरियल जोड़ा गया"), true)
            }
        }
    }

    // ---- Student questions ---------------------------------------------------------------

    private fun loadQuestions() {
        val box = questionsBox ?: return
        val local = LocalQuestions(prefs).all()
        val uid = Cloud.uid(this)
        if (!Cloud.ready(this) || uid == null) {
            showQuestions(box, local)
            return
        }
        box.removeAllViews()
        box.addView(body(tr("Loading questions", "सवाल लोड हो रहे हैं")))
        Cloud.fetchQuestions(this, if (prefs.isAdmin) null else uid) { remote ->
            if (!isFinishing && !isDestroyed) showQuestions(box, local + remote)
        }
    }

    private fun showQuestions(box: LinearLayout, list: List<Question>) {
        box.removeAllViews()
        if (list.isEmpty()) {
            box.addView(body(tr("No student questions yet.", "अभी छात्रों का कोई सवाल नहीं है।")))
            return
        }
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        list.forEach { q ->
            val state = if (q.answered) tr("Answered", "जवाब दिया गया") else tr("New", "नया")
            val whenAsked = if (q.createdAt > 0) format.format(Date(q.createdAt)) else ""
            box.addView(
                body(
                    listOf(
                        q.studentName.ifBlank { tr("Student", "छात्र") },
                        "${tr("Class", "कक्षा")}: ${q.classTitle}",
                        listOf(state, whenAsked).filter { it.isNotBlank() }.joinToString(", ")
                    ).joinToString("\n")
                )
            )
            val play = bigButton(tr("Play question", "सवाल चलाएँ"), weighted = true) {}
            play.tag = q.studentName
            play.setOnClickListener { playQuestion(q, play) }
            setPlayLabel(play, false)
            val buttons = mutableListOf<View>(play)
            if (!q.answered) {
                buttons += bigButton(
                    tr("Mark answered", "जवाब दिया"),
                    tr("Mark the question from ${q.studentName} as answered", "${q.studentName} के सवाल को जवाब दिया हुआ चिह्नित करें"),
                    true
                ) {
                    if (q.id.startsWith("q_")) LocalQuestions(prefs).markAnswered(q.id) else Cloud.markAnswered(this, q.id)
                    toast(tr("Marked as answered", "जवाब दिया हुआ चिह्नित किया"))
                    loadQuestions()
                }
            }
            box.addView(row(*buttons.toTypedArray()))
        }
    }

    private fun playQuestion(q: Question, button: Button) {
        if (playingId == q.id && questionPlayer.isPlaying) {
            questionPlayer.pause()
            setPlayLabel(button, false)
            return
        }
        if (playingId == q.id && questionPlayer.ready) {
            questionPlayer.start()
            setPlayLabel(button, true)
            return
        }
        playingButton?.let { setPlayLabel(it, false) }
        playingId = q.id
        playingButton = button
        questionPlayer.load(q.audio, 0, true, 1f)
        setPlayLabel(button, true)
    }

    private fun setPlayLabel(button: Button, playing: Boolean) {
        val name = (button.tag as? String).orEmpty().ifBlank { tr("a student", "एक छात्र") }
        button.text = if (playing) tr("Pause question", "सवाल रोकें") else tr("Play question", "सवाल चलाएँ")
        button.contentDescription = if (playing) tr("Pause the question from $name", "$name का सवाल रोकें")
        else tr("Play the question from $name", "$name का सवाल चलाएँ")
    }
}
