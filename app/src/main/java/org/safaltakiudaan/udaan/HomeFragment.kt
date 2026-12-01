package org.safaltakiudaan.udaan

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.fragment.app.Fragment

class HomeFragment : Fragment() {
    private lateinit var content: LinearLayout

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        content = requireContext().column()
        return ScrollView(requireContext()).apply { addView(content) }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        rebuild()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (!hidden) rebuild()
    }

    private fun rebuild() {
        val ctx = context ?: return
        val main = activity as? MainActivity
        val prefs = AppPrefs(ctx)
        content.removeAllViews()

        content.addView(ctx.heading(APP_NAME, 30f))
        content.addView(
            ctx.body(
                if (prefs.displayName.isNotBlank()) tr("Welcome, ${prefs.displayName}", "स्वागत है, ${prefs.displayName}")
                else tr("Welcome", "स्वागत है")
            )
        )
        if (prefs.isGuest) {
            content.addView(
                ctx.body(
                    tr(
                        "You are using the app as a guest. Free tutorials and previews only.",
                        "आप अतिथि के रूप में ऐप इस्तेमाल कर रहे हैं। केवल मुफ़्त ट्यूटोरियल और प्रीव्यू उपलब्ध हैं।"
                    )
                )
            )
            content.addView(
                ctx.bigButton(tr("Log in for full access", "पूरी पहुँच के लिए लॉगिन करें")) { ctx.openLogin() }
            )
        }

        content.addView(ctx.heading(tr("Continue listening", "सुनना जारी रखें"), 20f))
        val last = prefs.lastItem
        if (last != null) {
            val pos = prefs.position(last.id)
            val from = if (pos >= 1000) tr(", from ${spokenTime(pos)}", ", ${spokenTime(pos)} से") else ""
            content.addView(
                ctx.bigButton(
                    tr("Resume: ${last.title}", "फिर शुरू करें: ${last.title}"),
                    tr("Resume ${last.title}$from", "${last.title} फिर शुरू करें$from")
                ) { main?.resumeLast(last) }
            )
        } else {
            content.addView(
                ctx.body(tr("Nothing played yet. Open the Classes tab to start.", "अभी कुछ नहीं चलाया गया। शुरू करने के लिए कक्षाएँ टैब खोलें।"))
            )
        }

        content.addView(ctx.heading(tr("Shortcuts", "शॉर्टकट"), 20f))
        content.addView(ctx.bigButton(tr("Document tab", "दस्तावेज़ टैब"), tr("Go to the Document tab", "दस्तावेज़ टैब पर जाएँ")) { main?.showTab(R.id.nav_document) })
        content.addView(ctx.bigButton(tr("Recorded classes", "रिकॉर्डेड कक्षाएँ")) { main?.showTab(R.id.nav_classes) })
        content.addView(ctx.bigButton(tr("Live class", "लाइव कक्षा"), tr("Open the live audio class", "लाइव ऑडियो कक्षा खोलें")) { main?.openLive() })
        content.addView(ctx.bigButton(tr("Tutorials", "ट्यूटोरियल"), tr("Open YouTube tutorials", "YouTube ट्यूटोरियल खोलें")) { main?.openTutorials() })
        if (prefs.role == "teacher") {
            content.addView(
                ctx.bigButton(tr("Teacher dashboard", "शिक्षक डैशबोर्ड")) {
                    startActivity(Intent(ctx, TeacherActivity::class.java))
                }
            )
        }
        content.addView(ctx.bigButton(tr("Settings", "सेटिंग्स")) { startActivity(Intent(ctx, SettingsActivity::class.java)) })
        content.addView(ctx.bigButton(tr("About and contact", "परिचय और संपर्क")) { info(ctx, "about") })
        content.addView(ctx.bigButton(tr("Help", "सहायता")) { info(ctx, "help") })
        content.addView(ctx.bigButton(tr("Feedback", "प्रतिक्रिया")) { info(ctx, "feedback") })
        content.addView(
            ctx.bigButton(tr("Replay introduction", "परिचय दोबारा देखें"), tr("Replay the introduction", "परिचय दोबारा देखें")) {
                main?.let { showOnboarding(it, replay = true) }
            }
        )
        content.addView(
            ctx.bigButton(tr("Travel Mode (Coming Soon)", "ट्रैवल मोड (जल्द आ रहा है)"), tr("Travel Mode, Coming Soon", "ट्रैवल मोड, जल्द आ रहा है")) {
                AlertDialog.Builder(ctx)
                    .setTitle(tr("Travel Mode — Coming Soon", "ट्रैवल मोड — जल्द आ रहा है"))
                    .setMessage(tr("Travel Mode — Coming Soon", "ट्रैवल मोड — जल्द आ रहा है"))
                    .setPositiveButton(tr("OK", "ठीक है"), null)
                    .show()
            }
        )
    }

    private fun info(ctx: Context, type: String) {
        startActivity(Intent(ctx, InfoActivity::class.java).putExtra("type", type))
    }
}
