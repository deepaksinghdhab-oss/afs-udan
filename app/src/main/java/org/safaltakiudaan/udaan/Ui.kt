package org.safaltakiudaan.udaan

import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import java.util.Locale

const val APP_NAME = "AFS Udaan"
const val FOUNDATION = "Safalta Ki Udaan Foundation"
const val ORGANIZATION = "Safalta Ki Udaan"
const val DEVELOPER = "Deepak Singh Rajput"
const val DEVELOPER_ROLE = "Founder of Safalta Ki Udaan"
const val CONTACT_NUMBER = "9355247892"
const val WHATSAPP_NUMBER = "91$CONTACT_NUMBER"
const val PREVIEW_LIMIT_MS = 180_000

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

fun speedText(rate: Float): String = String.format(Locale.US, "%.2fx", rate)

fun speedSpoken(rate: Float): String = String.format(Locale.US, "%.2f %s", rate, tr("times", "गुना"))

fun Context.bigButton(text: String, desc: String? = null, weighted: Boolean = false, onClick: () -> Unit): Button =
    Button(this).apply {
        this.text = text
        contentDescription = desc ?: text
        textSize = 18f
        isAllCaps = false
        minHeight = dp(64)
        minimumHeight = dp(64)
        setOnClickListener { onClick() }
        layoutParams = (if (weighted) LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        else LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)).apply { setMargins(dp(8), dp(6), dp(8), dp(6)) }
    }

fun Context.heading(text: String, size: Float = 26f): TextView = TextView(this).apply {
    this.text = text
    textSize = size
    setPadding(dp(16), dp(16), dp(16), dp(8))
    ViewCompat.setAccessibilityHeading(this, true)
}

fun Context.body(text: String, size: Float = 18f): TextView = TextView(this).apply {
    this.text = text
    textSize = size
    setPadding(dp(16), dp(8), dp(16), dp(8))
}

fun Context.field(hint: String, multiline: Boolean = false, type: Int = InputType.TYPE_CLASS_TEXT): EditText =
    EditText(this).apply {
        this.hint = hint
        textSize = 18f
        inputType = if (multiline) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE else type
        if (multiline) {
            minLines = 4
            gravity = Gravity.TOP
        }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            setMargins(dp(8), dp(6), dp(8), dp(6))
        }
    }

fun Context.row(vararg views: View) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    views.forEach { addView(it) }
}

fun Context.column() = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(8), dp(8), dp(8), dp(24))
}

fun Context.openLogin() {
    AppPrefs(this).entered = false
    startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
}

/** Tells a guest why something needs a login and offers to go to the login screen. */
fun Context.promptLogin(message: String) {
    AlertDialog.Builder(this)
        .setTitle(tr("Login required", "लॉगिन ज़रूरी है"))
        .setMessage(message)
        .setPositiveButton(tr("Log in", "लॉगिन करें")) { _, _ -> openLogin() }
        .setNegativeButton(tr("Not now", "अभी नहीं"), null)
        .show()
}
