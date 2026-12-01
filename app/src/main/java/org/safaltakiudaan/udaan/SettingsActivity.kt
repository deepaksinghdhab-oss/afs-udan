package org.safaltakiudaan.udaan

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat

class SettingsActivity : AppCompatActivity() {
    private lateinit var prefs: AppPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Settings", "सेटिंग्स")
        prefs = AppPrefs(this)
        val col = column()
        col.addView(heading(tr("Settings", "सेटिंग्स")))

        col.addView(
            SwitchCompat(this).apply {
                text = tr("Dark mode", "डार्क मोड")
                textSize = 20f
                minHeight = dp(64)
                isChecked = prefs.darkMode
                setPadding(dp(16), 0, dp(16), 0)
                setOnCheckedChangeListener { _, on ->
                    prefs.darkMode = on
                    AppCompatDelegate.setDefaultNightMode(
                        if (on) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                    )
                }
            }
        )

        col.addView(heading(tr("App language", "ऐप की भाषा"), 20f))
        val english = radio("English")
        val hindi = radio("हिन्दी (Hindi)")
        val languageGroup = RadioGroup(this).apply {
            setPadding(dp(16), 0, dp(16), 0)
            addView(english)
            addView(hindi)
            check(if (prefs.appLanguage == "hi") hindi.id else english.id)
            setOnCheckedChangeListener { _, id ->
                val code = if (id == hindi.id) "hi" else "en"
                if (code != prefs.appLanguage) {
                    prefs.appLanguage = code
                    Lang.hindi = code == "hi"
                    recreate()
                }
            }
        }
        col.addView(languageGroup)
        col.addView(
            body(
                tr(
                    "Reading language is detected automatically from the text.",
                    "पढ़ने की भाषा टेक्स्ट से अपने-आप पहचानी जाती है।"
                )
            )
        )

        col.addView(heading(tr("Reading voice", "पढ़ने की आवाज़"), 20f))
        val online = radio(tr("Online voice (Google, needs internet)", "ऑनलाइन आवाज़ (Google, इंटरनेट ज़रूरी)"))
        val device = radio(tr("Device voice only", "सिर्फ़ डिवाइस की आवाज़"))
        col.addView(
            RadioGroup(this).apply {
                setPadding(dp(16), 0, dp(16), 0)
                addView(online)
                addView(device)
                check(if (prefs.onlineVoice) online.id else device.id)
                setOnCheckedChangeListener { _, id -> prefs.onlineVoice = id == online.id }
            }
        )

        speedControl(col, tr("Reading speed", "पढ़ने की गति"), 0.5f, 2.5f, { prefs.speechRate }) { prefs.speechRate = it }
        speedControl(col, tr("Class playback speed", "कक्षा की प्लेबैक गति"), 0.5f, 2.0f, { prefs.playbackRate }) { prefs.playbackRate = it }

        col.addView(heading(tr("Online voice address (optional)", "ऑनलाइन आवाज़ का पता (वैकल्पिक)"), 20f))
        col.addView(
            body(
                tr(
                    "Leave empty to use the default. The address must contain {text} and may contain {lang}.",
                    "डिफ़ॉल्ट के लिए खाली छोड़ें। पते में {text} होना चाहिए और {lang} भी हो सकता है।"
                )
            )
        )
        val voiceUrl = field(tr("Online voice address", "ऑनलाइन आवाज़ का पता"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        voiceUrl.setText(prefs.onlineUrl)
        col.addView(voiceUrl)
        col.addView(bigButton(tr("Save voice address", "आवाज़ का पता सहेजें")) {
            prefs.onlineUrl = voiceUrl.text.toString()
            toast(tr("Voice address saved", "आवाज़ का पता सहेजा गया"))
        })

        col.addView(heading(tr("Live class stream (optional)", "लाइव कक्षा स्ट्रीम (वैकल्पिक)"), 20f))
        col.addView(
            body(
                tr(
                    "Used when no live class is announced online. Use an https audio stream address.",
                    "जब ऑनलाइन कोई लाइव कक्षा घोषित न हो तब इस्तेमाल होता है। https ऑडियो स्ट्रीम का पता लिखें।"
                )
            )
        )
        val live = field(tr("Live stream address", "लाइव स्ट्रीम का पता"), type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        live.setText(prefs.liveUrl)
        col.addView(live)
        col.addView(bigButton(tr("Save stream address", "स्ट्रीम का पता सहेजें")) {
            prefs.liveUrl = live.text.toString()
            toast(tr("Live stream address saved", "लाइव स्ट्रीम का पता सहेजा गया"))
        })

        col.addView(heading(tr("More", "और"), 20f))
        col.addView(bigButton(tr("About and contact", "परिचय और संपर्क")) {
            startActivity(Intent(this, InfoActivity::class.java).putExtra("type", "about"))
        })
        val accountLabel = if (prefs.isGuest) tr("Log in", "लॉगिन करें") else tr("Sign out or switch account", "साइन आउट या खाता बदलें")
        col.addView(bigButton(accountLabel) {
            Cloud.signOut(this)
            prefs.role = "guest"
            prefs.displayName = ""
            openLogin()
        })
        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun radio(label: String) = RadioButton(this).apply {
        id = android.view.View.generateViewId()
        text = label
        textSize = 20f
        minHeight = dp(64)
    }

    private fun speedControl(col: LinearLayout, label: String, min: Float, max: Float, get: () -> Float, set: (Float) -> Unit) {
        col.addView(heading(label, 20f))
        val value = body("", 20f)
        fun refresh() {
            value.text = speedText(get())
            value.contentDescription = "$label ${speedSpoken(get())}"
        }
        fun change(delta: Float) {
            set((get() + delta).coerceIn(min, max))
            refresh()
            value.announceForAccessibility("$label ${speedSpoken(get())}")
        }
        refresh()
        col.addView(value)
        col.addView(
            row(
                bigButton(tr("Slower", "धीमा"), tr("Slower $label", "$label धीमी करें"), true) { change(-0.25f) },
                bigButton(tr("Faster", "तेज़"), tr("Faster $label", "$label तेज़ करें"), true) { change(0.25f) }
            )
        )
    }
}
