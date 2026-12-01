package org.safaltakiudaan.udaan

import android.content.Intent
import android.os.Bundle
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "$APP_NAME ${tr("Login", "लॉगिन")}"
        val prefs = AppPrefs(this)

        val fromLauncher = intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        if (savedInstanceState == null && fromLauncher) playChime()

        if (prefs.entered) {
            openMain()
            return
        }

        val col = column().apply { setPadding(dp(8), dp(40), dp(8), dp(16)) }
        col.addView(heading(APP_NAME, 34f))
        col.addView(body(tr("by $ORGANIZATION", "$ORGANIZATION की ओर से")))
        col.addView(body(tr("Choose how you want to continue.", "आगे बढ़ने का तरीका चुनें।")))
        col.addView(bigButton(tr("Student Login", "छात्र लॉगिन"), tr("Student login", "छात्र लॉगिन")) {
            startActivity(Intent(this, AuthActivity::class.java).putExtra("role", "student"))
        })
        col.addView(bigButton(tr("Teacher Login", "शिक्षक लॉगिन"), tr("Teacher login", "शिक्षक लॉगिन")) {
            startActivity(Intent(this, AuthActivity::class.java).putExtra("role", "teacher"))
        })
        col.addView(
            bigButton(
                tr("Continue as Guest", "अतिथि के रूप में जारी रखें"),
                tr("Continue as a guest. Free tutorials and previews only", "अतिथि के रूप में जारी रखें। केवल मुफ़्त ट्यूटोरियल और प्रीव्यू")
            ) {
                prefs.role = "guest"
                prefs.displayName = ""
                prefs.entered = true
                openMain()
            }
        )
        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
