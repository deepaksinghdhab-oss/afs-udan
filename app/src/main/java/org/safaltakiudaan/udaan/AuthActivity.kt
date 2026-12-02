package org.safaltakiudaan.udaan

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.widget.ScrollView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException

/** Student and teacher sign-in. Email and password for both, plus Google for students. */
@Suppress("DEPRECATION")
class AuthActivity : AppCompatActivity() {
    private lateinit var prefs: AppPrefs
    private val teacher: Boolean get() = intent.getStringExtra("role") == "teacher"

    private val googleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        handleGoogleResult(result.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPrefs(this)
        val screenTitle = if (teacher) tr("Teacher login", "शिक्षक लॉगिन") else tr("Student login", "छात्र लॉगिन")
        title = screenTitle

        val col = column()
        col.addView(heading(screenTitle))
        if (!Cloud.ready(this)) {
            col.addView(
                body(
                    tr(
                        "Firebase is not connected yet, so this runs in offline test mode. Nothing is checked on a server.",
                        "Firebase अभी जुड़ा नहीं है, इसलिए यह ऑफ़लाइन टेस्ट मोड में चल रहा है। सर्वर पर कुछ भी जाँचा नहीं जाता।"
                    )
                )
            )
        }
        if (!teacher) {
            col.addView(
                bigButton(tr("Sign in with Google", "Google से साइन इन करें"), tr("Sign in with Google", "Google से साइन इन करें")) { startGoogle() }
            )
        }
        val email = field(
            tr("Email address", "ईमेल पता"),
            type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )
        val password = field(
            tr("Password, at least 6 characters", "पासवर्ड, कम से कम 6 अक्षर"),
            type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        col.addView(email)
        col.addView(password)

        fun submit(register: Boolean) {
            val mail = email.text.toString().trim()
            val pass = password.text.toString()
            if (!Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
                email.error = tr("Enter a valid email address", "सही ईमेल पता लिखें")
                return
            }
            if (pass.length < 6) {
                password.error = tr("Password must be at least 6 characters", "पासवर्ड कम से कम 6 अक्षर का होना चाहिए")
                return
            }
            if (!Cloud.ready(this)) {
                finishLogin(mail.substringBefore("@"))
                return
            }
            Cloud.emailAuth(this, mail, pass, register) { ok, message ->
                if (ok) finishLogin(mail.substringBefore("@")) else toast(message)
            }
        }

        col.addView(bigButton(tr("Log in", "लॉगिन करें"), tr("Log in with email and password", "ईमेल और पासवर्ड से लॉगिन करें")) { submit(false) })
        col.addView(bigButton(tr("Create account", "खाता बनाएँ"), tr("Create a new account", "नया खाता बनाएँ")) { submit(true) })
        setScreen(col)
    }

    private fun startGoogle() {
        val client = Cloud.googleClient(this)
        if (client == null) {
            toast(
                tr(
                    "Google sign-in will work once Firebase is connected. Please use email, or continue as a guest.",
                    "Firebase जुड़ने के बाद Google साइन-इन काम करेगा। कृपया ईमेल इस्तेमाल करें या अतिथि के रूप में जारी रखें।"
                )
            )
            return
        }
        try {
            googleLauncher.launch(client.signInIntent)
        } catch (e: Exception) {
            toast(tr("Google sign-in could not be started", "Google साइन-इन शुरू नहीं हो सका"))
        }
    }

    private fun handleGoogleResult(data: Intent?) {
        val token = try {
            GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)?.idToken
        } catch (e: ApiException) {
            null
        }
        if (token == null) {
            toast(tr("Google sign-in was cancelled or failed", "Google साइन-इन रद्द हुआ या विफल रहा"))
            return
        }
        Cloud.signInWithGoogle(this, token) { ok, message ->
            if (ok) finishLogin(message) else toast(message)
        }
    }

    private fun finishLogin(name: String) {
        prefs.role = if (teacher) "teacher" else "student"
        prefs.entered = true
        if (name.isNotBlank()) prefs.displayName = name
        Cloud.saveUserProfile(this, prefs.role, prefs.displayName)
        Cloud.refreshAccount(this)
        val next = if (teacher) TeacherActivity::class.java else MainActivity::class.java
        startActivity(Intent(this, next).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
