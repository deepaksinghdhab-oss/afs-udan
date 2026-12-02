package org.safaltakiudaan.udaan

import android.content.DialogInterface
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Three-step introduction: Next, Next, then OK / Start. Replays never change the saved choice. */
fun showOnboarding(activity: AppCompatActivity, replay: Boolean = false) {
    val prefs = AppPrefs(activity)
    val steps = listOf(
        tr("Welcome to $APP_NAME", "$APP_NAME में आपका स्वागत है") to
            tr(
                "$APP_NAME is from $FOUNDATION. It reads PDFs and text aloud and brings audio classes for blind and low vision learners.",
                "$APP_NAME, $FOUNDATION की ओर से है। यह PDF और टेक्स्ट को बोलकर पढ़ता है और नेत्रहीन व कम दृष्टि वाले विद्यार्थियों के लिए ऑडियो कक्षाएँ लाता है।"
            ),
        tr("Three tabs at the bottom", "नीचे तीन टैब") to
            tr(
                "Home has your last class and shortcuts. Document reads PDFs and text. Classes has recorded classes, live classes and tutorials.",
                "होम में आपकी पिछली कक्षा और शॉर्टकट हैं। दस्तावेज़ टैब PDF और टेक्स्ट पढ़ता है। कक्षाएँ टैब में रिकॉर्डेड कक्षाएँ, लाइव कक्षाएँ और ट्यूटोरियल हैं।"
            ),
        tr("Free to try", "मुफ़्त आज़माएँ") to
            tr(
                "You can use the app without logging in. As a guest you can preview free tutorials. Log in as a student or teacher for full access.",
                "आप बिना लॉगिन के ऐप इस्तेमाल कर सकते हैं। अतिथि के रूप में मुफ़्त ट्यूटोरियल का प्रीव्यू मिलता है। पूरी पहुँच के लिए छात्र या शिक्षक के रूप में लॉगिन करें।"
            )
    )
    val lastStep = steps.size - 1
    var step = 0

    fun stepText(): String {
        val (title, text) = steps[step]
        return tr("Step ${step + 1} of ${steps.size}. ", "चरण ${step + 1} / ${steps.size}। ") + "$title. $text"
    }

    val message = TextView(activity).apply {
        textSize = 18f
        setPadding(activity.dp(24), activity.dp(16), activity.dp(24), activity.dp(8))
        text = stepText()
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    val dontShow = CheckBox(activity).apply {
        text = tr("Don't show again", "फिर न दिखाएँ")
        textSize = 18f
        minHeight = activity.dp(64)
        setPadding(activity.dp(16), 0, activity.dp(16), 0)
        isChecked = !replay && prefs.hideWelcome
        visibility = View.GONE
    }
    val content = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        addView(message)
        addView(dontShow)
    }

    val dialog = AlertDialog.Builder(activity)
        .setTitle(tr("$APP_NAME introduction", "$APP_NAME का परिचय"))
        .setView(content)
        .setPositiveButton(tr("Next", "आगे"), null)
        .create()

    fun updateButton() {
        dontShow.visibility = if (step == lastStep) View.VISIBLE else View.GONE
        val label = if (step == lastStep) tr("OK, Start", "ठीक है, शुरू करें") else tr("Next", "आगे")
        dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.apply {
            text = label
            contentDescription = label
        }
    }

    dialog.setOnShowListener {
        updateButton()
        dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setOnClickListener {
            if (step < lastStep) {
                step++
                message.text = stepText()
                updateButton()
            } else {
                if (!replay) prefs.onboardingDone = true
                dialog.dismiss()
            }
        }
    }
    dialog.setOnDismissListener {
        if (!replay && dontShow.isChecked) prefs.hideWelcome = true
    }
    dialog.show()
}
