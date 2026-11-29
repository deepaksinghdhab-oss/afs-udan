package org.safaltakiudaan.udaan

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Udaan Login"
        if (prefs().getBoolean("entered", false)) { enter(false); return }

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(48), dp(8), dp(16)) }
        col.addView(heading("Udaan", 34f))
        col.addView(body("by $FOUNDATION"))
        col.addView(body("Sign in to continue, or skip login to start reading right away."))
        col.addView(bigButton("Sign in with Google", "Sign in with Google") {
            AuthManager.signInWithGoogle(this) { ok, msg ->
                if (ok) enter(true) else Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        })
        col.addView(bigButton("Skip Login / Continue", "Skip login and continue") { enter(true) })
        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun enter(remember: Boolean) {
        if (remember) prefs().edit().putBoolean("entered", true).apply()
        startActivity(Intent(this, MainActivity::class.java).apply { data = intent.data; action = intent.action })
        finish()
    }
}
