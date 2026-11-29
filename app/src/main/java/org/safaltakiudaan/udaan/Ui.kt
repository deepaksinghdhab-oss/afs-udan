package org.safaltakiudaan.udaan

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat

const val FOUNDATION = "Safalta Ki Udaan Foundation"
const val DEVELOPER = "Deepak Singh Rajput"
const val WHATSAPP_NUMBER = "919355247892" // 91 = India country code for 9355247892

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.prefs() = getSharedPreferences("udaan", Context.MODE_PRIVATE)

/** Large (min 64dp) button with a content description. weighted=true for use in a horizontal row. */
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
    this.text = text; textSize = size; setPadding(dp(16), dp(16), dp(16), dp(8))
    setTextColor(0xFF111111.toInt())
    ViewCompat.setAccessibilityHeading(this, true)
}

fun Context.body(text: String, size: Float = 18f): TextView = TextView(this).apply {
    this.text = text; textSize = size; setPadding(dp(16), dp(8), dp(16), dp(8))
    setTextColor(0xFF222222.toInt())
}

fun Context.row(vararg v: android.view.View) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    v.forEach { addView(it) }
}
