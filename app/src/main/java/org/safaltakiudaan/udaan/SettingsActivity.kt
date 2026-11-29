package org.safaltakiudaan.udaan

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {
    private lateinit var speedLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Settings"
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(16), dp(8), dp(16)) }
        col.addView(heading("Settings"))
        col.addView(heading("Reading language", 20f))
        val group = RadioGroup(this).apply { setPadding(dp(16), 0, dp(16), 0) }
        val en = RadioButton(this).apply { id = 1; text = "English"; textSize = 20f; minHeight = dp(64); contentDescription = "English" }
        val hi = RadioButton(this).apply { id = 2; text = "हिन्दी (Hindi)"; textSize = 20f; minHeight = dp(64); contentDescription = "Hindi" }
        group.addView(en); group.addView(hi)
        group.check(if (prefs().getString("lang", "en") == "hi") 2 else 1)
        group.setOnCheckedChangeListener { _, id ->
            prefs().edit().putString("lang", if (id == 2) "hi" else "en").apply()
            Toast.makeText(this, if (id == 2) "Hindi selected" else "English selected", Toast.LENGTH_SHORT).show()
        }
        col.addView(group)
        col.addView(body("If Hindi sounds wrong, install the Hindi voice in your phone's Text-to-speech settings."))

        col.addView(heading("Default speech speed", 20f))
        speedLabel = body("", 20f)
        col.addView(speedLabel)
        col.addView(row(
            bigButton("Slower", "Decrease speech speed", true) { change(-0.25f) },
            bigButton("Faster", "Increase speech speed", true) { change(0.25f) }))
        show()
        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun rate() = prefs().getFloat("rate", 1.0f)
    private fun show() { speedLabel.text = "Speed: ${"%.2f".format(rate())}x" }
    private fun change(d: Float) {
        val r = (rate() + d).coerceIn(0.5f, 2.5f)
        prefs().edit().putFloat("rate", r).apply()
        show()
    }
}
