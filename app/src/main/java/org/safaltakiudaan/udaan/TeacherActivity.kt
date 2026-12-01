package org.safaltakiudaan.udaan

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.MimeTypeMap
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class TeacherActivity : AppCompatActivity() {
    private lateinit var prefs: AppPrefs
    private var titleField: EditText? = null
    private var statusView: TextView? = null
    private var classFree = false
    private var lastAnnounced = -1

    private val audioPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) upload(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Teacher", "शिक्षक")
        prefs = AppPrefs(this)
        if (prefs.role != "teacher") {
            startActivity(Intent(this, AuthActivity::class.java).putExtra("role", "teacher"))
            finish()
            return
        }
        if (prefs.teacherName.isBlank()) form() else dashboard()
    }

    private fun showScreen(col: View) {
        setContentView(ScrollView(this).apply { addView(col) })
    }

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
        val experience = radioGroup(tr("Experienced", "अनुभवी"), tr("Fresher", "फ्रेशर"))
        col.addView(experience)
        col.addView(body(tr("Gender", "लिंग")))
        val gender = radioGroup(tr("Male", "पुरुष"), tr("Female", "महिला"), tr("Other", "अन्य"))
        col.addView(gender)

        col.addView(
            bigButton(tr("Save and continue", "सहेजें और आगे बढ़ें"), tr("Save teacher details and continue", "शिक्षक का विवरण सहेजें और आगे बढ़ें")) {
                saveForm(name, username, subject, checkedIndex(experience), checkedIndex(gender))
            }
        )
        showScreen(col)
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
                }
                dashboard()
            }
        }
    }

    private fun radioGroup(vararg options: String): RadioGroup = RadioGroup(this).apply {
        setPadding(dp(16), 0, dp(16), 0)
        options.forEach { label ->
            addView(RadioButton(context).apply {
                id = View.generateViewId()
                text = label
                textSize = 20f
                minHeight = dp(64)
            })
        }
    }

    private fun checkedIndex(group: RadioGroup): Int {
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

    private fun dashboard() {
        val col = column()
        col.addView(heading(tr("Teacher Dashboard", "शिक्षक डैशबोर्ड")))
        col.addView(body("${prefs.teacherName}\n${tr("Subject", "विषय")}: ${prefs.teacherSubject}"))

        col.addView(heading(tr("Upload audio class", "ऑडियो कक्षा अपलोड करें"), 20f))
        val classTitle = field(tr("Class title", "कक्षा का शीर्षक"))
        titleField = classTitle
        col.addView(classTitle)
        col.addView(checkBox(tr("Free for guests (3 minute preview)", "अतिथियों के लिए मुफ़्त (3 मिनट का प्रीव्यू)")) { classFree = it })
        col.addView(
            bigButton(tr("Upload Audio", "ऑडियो अपलोड करें"), tr("Choose an audio file to upload", "अपलोड के लिए ऑडियो फ़ाइल चुनें")) {
                if (classTitle.text.toString().trim().isEmpty()) {
                    classTitle.error = tr("Enter a class title first", "पहले कक्षा का शीर्षक लिखें")
                    toast(tr("Enter a class title first", "पहले कक्षा का शीर्षक लिखें"))
                } else {
                    audioPicker.launch(arrayOf("audio/*"))
                }
            }
        )

        col.addView(heading(tr("Add YouTube tutorial", "YouTube ट्यूटोरियल जोड़ें"), 20f))
        val tutorialTitle = field(tr("Tutorial title", "ट्यूटोरियल का शीर्षक"))
        val tutorialLink = field(tr("YouTube link", "YouTube लिंक"), type = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI)
        var tutorialFree = false
        col.addView(tutorialTitle)
        col.addView(tutorialLink)
        col.addView(checkBox(tr("Free for guests", "अतिथियों के लिए मुफ़्त")) { tutorialFree = it })
        col.addView(
            bigButton(tr("Add tutorial", "ट्यूटोरियल जोड़ें"), tr("Add this YouTube tutorial", "यह YouTube ट्यूटोरियल जोड़ें")) {
                addTutorial(tutorialTitle, tutorialLink, tutorialFree)
            }
        )

        val status = body("")
        statusView = status
        col.addView(status)
        col.addView(
            bigButton(tr("Open the app", "ऐप खोलें"), tr("Go to the main app", "मुख्य ऐप पर जाएँ")) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
        )
        showScreen(col)
    }

    private fun addTutorial(title: EditText, link: EditText, free: Boolean) {
        val name = title.text.toString().trim()
        val url = link.text.toString().trim()
        when {
            name.isEmpty() -> title.error = tr("Enter a tutorial title", "ट्यूटोरियल का शीर्षक लिखें")
            !YouTube.isYouTubeLink(url) -> link.error = tr("Enter a valid YouTube link", "सही YouTube लिंक लिखें")
            else -> {
                val tutorial = Tutorial("local_${System.currentTimeMillis()}", name, url, free)
                LocalTutorials(prefs).add(tutorial)
                Cloud.saveTutorial(this, tutorial)
                title.text.clear()
                link.text.clear()
                setStatus(tr("Tutorial added", "ट्यूटोरियल जोड़ा गया"), true)
            }
        }
    }

    private fun setStatus(text: String, announce: Boolean = false) {
        statusView?.text = text
        if (announce) statusView?.announceForAccessibility(text)
    }

    private fun upload(uri: Uri) {
        val classTitle = titleField?.text?.toString()?.trim().orEmpty()
        if (classTitle.isEmpty()) {
            toast(tr("Enter a class title first", "पहले कक्षा का शीर्षक लिखें"))
            return
        }
        lastAnnounced = -1
        setStatus(tr("Uploading, please wait", "अपलोड हो रहा है, कृपया प्रतीक्षा करें"), true)
        if (!Cloud.ready(this)) {
            saveLocally(uri, classTitle)
            return
        }
        Cloud.uploadClass(
            this, uri, classTitle, prefs.teacherName, classFree,
            { percent ->
                val announce = percent % 25 == 0 && percent != lastAnnounced
                if (announce) lastAnnounced = percent
                setStatus(tr("Uploading $percent percent", "$percent प्रतिशत अपलोड हुआ"), announce)
            },
            { ok, message ->
                setStatus(
                    if (ok) tr("Upload complete", "अपलोड पूरा हुआ") else tr("Upload failed. $message", "अपलोड विफल रहा। $message"),
                    true
                )
            }
        )
    }

    private fun saveLocally(uri: Uri, classTitle: String) {
        val app = applicationContext
        val teacher = prefs.teacherName
        val free = classFree
        Thread {
            val saved: AudioItem? = try {
                val ext = MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(app.contentResolver.getType(uri)) ?: "mp3"
                val dir = File(app.filesDir, "audio").apply { mkdirs() }
                val target = File(dir, "class_${System.currentTimeMillis()}.$ext")
                val copied = app.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                    true
                } ?: false
                if (copied) AudioItem("local_${target.name}", classTitle, teacher, target.absolutePath, free) else null
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (saved != null) {
                    LocalLibrary(prefs).add(saved)
                    setStatus(
                        tr(
                            "Saved on this device. It now appears under Recorded classes.",
                            "इस डिवाइस पर सहेजा गया। यह अब रिकॉर्डेड कक्षाओं में दिखेगा।"
                        ), true
                    )
                } else {
                    setStatus(tr("Could not save this audio file", "यह ऑडियो फ़ाइल सहेजी नहीं जा सकी"), true)
                }
            }
        }.start()
    }
}
