package org.safaltakiudaan.udaan

import android.content.Context
import org.json.JSONException
import org.json.JSONObject

const val DEFAULT_ONLINE_VOICE_URL = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl={lang}&q={text}"

class AppPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("udaan", Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = sp.getBoolean("dark", false)
        set(v) { sp.edit().putBoolean("dark", v).apply() }

    var appLanguage: String
        get() = sp.getString("appLang", "en") ?: "en"
        set(v) { sp.edit().putString("appLang", v).apply() }

    var onlineVoice: Boolean
        get() = sp.getBoolean("onlineVoice", true)
        set(v) { sp.edit().putBoolean("onlineVoice", v).apply() }

    var onlineUrl: String
        get() = sp.getString("onlineUrl", "") ?: ""
        set(v) { sp.edit().putString("onlineUrl", v.trim()).apply() }

    val onlineTemplate: String
        get() = onlineUrl.takeIf { it.contains("{text}") } ?: DEFAULT_ONLINE_VOICE_URL

    var speechRate: Float
        get() = sp.getFloat("speechRate", 1.0f)
        set(v) { sp.edit().putFloat("speechRate", v).apply() }

    var playbackRate: Float
        get() = sp.getFloat("playbackRate", 1.0f)
        set(v) { sp.edit().putFloat("playbackRate", v).apply() }

    var hideWelcome: Boolean
        get() = sp.getBoolean("hideWelcome", false)
        set(v) { sp.edit().putBoolean("hideWelcome", v).apply() }

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboardingDone", false)
        set(v) { sp.edit().putBoolean("onboardingDone", v).apply() }

    var entered: Boolean
        get() = sp.getBoolean("entered", false)
        set(v) { sp.edit().putBoolean("entered", v).apply() }

    var role: String
        get() = sp.getString("role", "guest") ?: "guest"
        set(v) { sp.edit().putString("role", v).apply() }

    val isGuest: Boolean get() = role == "guest"

    var displayName: String
        get() = sp.getString("displayName", "") ?: ""
        set(v) { sp.edit().putString("displayName", v).apply() }

    var liveUrl: String
        get() = sp.getString("liveUrl", "") ?: ""
        set(v) { sp.edit().putString("liveUrl", v.trim()).apply() }

    var teacherName: String
        get() = sp.getString("teacherName", "") ?: ""
        set(v) { sp.edit().putString("teacherName", v).apply() }

    var teacherSubject: String
        get() = sp.getString("teacherSubject", "") ?: ""
        set(v) { sp.edit().putString("teacherSubject", v).apply() }

    var libraryJson: String
        get() = sp.getString("library", "[]") ?: "[]"
        set(v) { sp.edit().putString("library", v).apply() }

    var tutorialsJson: String
        get() = sp.getString("tutorials", "[]") ?: "[]"
        set(v) { sp.edit().putString("tutorials", v).apply() }

    var lastItem: AudioItem?
        get() = try {
            sp.getString("lastItem", null)
                ?.let { AudioItem.fromJson(JSONObject(it)) }
                ?.takeIf { it.id.isNotBlank() && it.source.isNotBlank() }
        } catch (e: JSONException) {
            null
        }
        set(v) { sp.edit().putString("lastItem", v?.toJson()?.toString()).apply() }

    fun position(id: String): Int = sp.getInt("pos_$id", 0)

    fun savePosition(id: String, ms: Int) {
        sp.edit().putInt("pos_$id", ms.coerceAtLeast(0)).apply()
    }

    var isAdmin: Boolean
        get() = sp.getBoolean("isAdmin", false)
        set(v) { sp.edit().putBoolean("isAdmin", v).apply() }

    var blocked: Boolean
        get() = sp.getBoolean("blocked", false)
        set(v) { sp.edit().putBoolean("blocked", v).apply() }

    var guestReadMs: Long
        get() = sp.getLong("guestReadMs", 0L)
        set(v) { sp.edit().putLong("guestReadMs", v).apply() }

    var questionsJson: String
        get() = sp.getString("questions", "[]") ?: "[]"
        set(v) { sp.edit().putString("questions", v).apply() }

    fun asked(name: String): Boolean = sp.getBoolean("asked_$name", false)

    fun markAsked(name: String) {
        sp.edit().putBoolean("asked_$name", true).apply()
    }
}
