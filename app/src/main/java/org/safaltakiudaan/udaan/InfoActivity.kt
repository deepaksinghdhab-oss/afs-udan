package org.safaltakiudaan.udaan

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** One screen reused for Help, Feedback and About. */
class InfoActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val type = intent.getStringExtra("type") ?: "help"
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(16), dp(8), dp(24)) }
        when (type) {
            "help" -> { title = "Help"; help(col) }
            "feedback" -> { title = "Feedback"; feedback(col) }
            else -> { title = "About / Developer"; about(col) }
        }
        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun help(c: LinearLayout) {
        c.addView(heading("Help"))
        c.addView(heading("Open a PDF from storage", 20f))
        c.addView(body("1. On the main screen choose Open PDF from Storage.\n2. Pick a file in the phone's file picker.\n3. Reading starts after you press Play."))
        c.addView(heading("Open a PDF or text from WhatsApp", 20f))
        c.addView(body("Open the file in WhatsApp, choose Share or Open with, then pick Udaan. Reading starts immediately."))
        c.addView(heading("Controls", 20f))
        c.addView(body("Play or Pause is the large middle button. Previous and Next move between sections. Use Slower and Faster to change speed. Default speed and language are in Settings."))
        c.addView(heading("Text and audio sharing", 20f))
        c.addView(body("Paste or type text and choose Read This Text. Share Text sends the loaded text. Share Audio converts the current section to an audio file and opens the share sheet."))
        c.addView(heading("TalkBack tips", 20f))
        c.addView(body("Swipe right and left to move between buttons. Double tap to activate. The Menu button at the top opens the navigation drawer. Turn off TalkBack speech overlap by pausing Udaan while you explore."))
        c.addView(heading("Contact and Donate", 20f))
        c.addView(body("Write your message below, then press Donate Now. WhatsApp opens with it ready to send to $FOUNDATION."))
        val msg = EditText(this).apply {
            setText("Hello $FOUNDATION, I would like to connect / donate because: ")
            contentDescription = "Message to send on WhatsApp"
            textSize = 18f; minLines = 3; gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        c.addView(msg)
        c.addView(bigButton("Donate Now", "Donate Now. Opens WhatsApp") {
            val uri = Uri.parse("https://wa.me/$WHATSAPP_NUMBER?text=" + Uri.encode(msg.text.toString()))
            try { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            catch (e: ActivityNotFoundException) { Toast.makeText(this, "WhatsApp is not installed", Toast.LENGTH_LONG).show() }
        })
    }

    private fun feedback(c: LinearLayout) {
        c.addView(heading("Feedback"))
        c.addView(body("Tell us what works and what does not. Your message opens in the share sheet so you can send it by WhatsApp, email or any app."))
        val et = EditText(this).apply {
            hint = "Type your feedback"; contentDescription = "Feedback text box"
            textSize = 18f; minLines = 5; gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        c.addView(et)
        c.addView(bigButton("Send Feedback", "Send feedback") {
            val t = et.text.toString().trim()
            if (t.isEmpty()) { Toast.makeText(this, "Please type your feedback first", Toast.LENGTH_SHORT).show(); return@bigButton }
            val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "Udaan feedback:\n$t") }
            startActivity(Intent.createChooser(i, "Send feedback"))
        })
    }

    private fun about(c: LinearLayout) {
        c.addView(heading("About Udaan"))
        c.addView(body("Udaan is a simple, TalkBack-friendly reader that speaks PDF files and text aloud in English or Hindi."))
        c.addView(heading(FOUNDATION, 20f))
        c.addView(body("$FOUNDATION works to help people, especially the blind and visually impaired community, learn and grow with accessible technology."))
        c.addView(heading("Developer", 20f))
        c.addView(body(DEVELOPER))
        c.addView(body("Version 1.0"))
    }
}
