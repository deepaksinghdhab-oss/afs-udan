package org.safaltakiudaan.udaan

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity

/** Help, Feedback and About / Contact share this screen. */
class InfoActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val col = column()
        when (intent.getStringExtra("type")) {
            "feedback" -> { title = tr("Feedback", "प्रतिक्रिया"); feedback(col) }
            "about" -> { title = tr("About and contact", "परिचय और संपर्क"); about(col) }
            else -> { title = tr("Help", "सहायता"); help(col) }
        }
        setScreen(col)
    }

    private fun about(c: LinearLayout) {
        c.addView(heading(APP_NAME, 30f))
        c.addView(body(tr("Developer: $DEVELOPER", "डेवलपर: $DEVELOPER")))
        c.addView(body(ORGANIZATION))
        c.addView(body(tr(DEVELOPER_ROLE, "Safalta Ki Udaan के संस्थापक")))
        c.addView(body(tr("Version 1.2", "संस्करण 1.2")))
        c.addView(heading(tr("Contact", "संपर्क"), 22f))
        c.addView(body(tr("Official number: $CONTACT_NUMBER", "आधिकारिक नंबर: $CONTACT_NUMBER")))
        c.addView(
            bigButton(
                tr("Call $CONTACT_NUMBER", "$CONTACT_NUMBER पर कॉल करें"),
                tr("Call $CONTACT_NUMBER. Opens the phone dialer", "$CONTACT_NUMBER पर कॉल करें। फ़ोन डायलर खुलेगा")
            ) { dial() }
        )
        c.addView(
            bigButton(tr("Copy number", "नंबर कॉपी करें"), tr("Copy the number $CONTACT_NUMBER", "नंबर $CONTACT_NUMBER कॉपी करें")) { copyNumber() }
        )
    }

    private fun dial() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$CONTACT_NUMBER")))
        } catch (e: ActivityNotFoundException) {
            toast(tr("No phone app found. The number is $CONTACT_NUMBER", "कोई फ़ोन ऐप नहीं मिला। नंबर है $CONTACT_NUMBER"))
        } catch (e: SecurityException) {
            toast(tr("Could not open the dialer", "डायलर नहीं खुल सका"))
        }
    }

    private fun copyNumber() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        if (clipboard == null) {
            toast(tr("Could not copy the number", "नंबर कॉपी नहीं हो सका"))
            return
        }
        try {
            clipboard.setPrimaryClip(ClipData.newPlainText("Phone number", CONTACT_NUMBER))
            toast(tr("Number $CONTACT_NUMBER copied", "नंबर $CONTACT_NUMBER कॉपी हो गया"))
        } catch (e: Exception) {
            toast(tr("Could not copy the number", "नंबर कॉपी नहीं हो सका"))
        }
    }

    private fun help(c: LinearLayout) {
        c.addView(heading(tr("Help", "सहायता")))
        c.addView(heading(tr("Bottom tabs", "नीचे के टैब"), 20f))
        c.addView(body(tr(
            "Home has your last class to resume and shortcuts. Document reads PDFs and text aloud. Classes has Recorded, Live and Tutorials.",
            "होम में आपकी पिछली कक्षा और शॉर्टकट हैं। दस्तावेज़ PDF और टेक्स्ट बोलकर पढ़ता है। कक्षाएँ में रिकॉर्डेड, लाइव और ट्यूटोरियल हैं।"
        )))
        c.addView(heading(tr("Open a PDF", "PDF खोलें"), 20f))
        c.addView(body(tr(
            "In Document choose Open PDF or text file once, pick a file, then press Play. From WhatsApp, open the file, choose Share, then pick $APP_NAME. Reading starts at once. The reading language, Hindi or English, is detected from the text.",
            "दस्तावेज़ में एक बार PDF या टेक्स्ट फ़ाइल खोलें चुनें, फ़ाइल चुनें, फिर चलाएँ दबाएँ। WhatsApp से फ़ाइल खोलकर साझा करें चुनें और $APP_NAME चुनें। पढ़ना तुरंत शुरू होता है। पढ़ने की भाषा, हिन्दी या अंग्रेज़ी, टेक्स्ट से पहचानी जाती है।"
        )))
        c.addView(heading(tr("Online voice", "ऑनलाइन आवाज़"), 20f))
        c.addView(body(tr(
            "With internet, the reader uses an online voice, which is clearer for Hindi. Without internet it uses the voice on your phone. You can change this in Settings.",
            "इंटरनेट होने पर पढ़ने के लिए ऑनलाइन आवाज़ इस्तेमाल होती है, जो हिन्दी के लिए ज़्यादा साफ़ है। इंटरनेट न होने पर फ़ोन की आवाज़ इस्तेमाल होती है। इसे सेटिंग्स में बदल सकते हैं।"
        )))
        c.addView(heading(tr("Recorded classes", "रिकॉर्डेड कक्षाएँ"), 20f))
        c.addView(body(tr(
            "Pick a class from the list. Use Play or Pause, the position slider, and Slower or Faster. The app remembers where you stopped and resumes there.",
            "सूची से कक्षा चुनें। चलाएँ या रोकें, स्थिति स्लाइडर और धीमा या तेज़ इस्तेमाल करें। ऐप याद रखता है कि आप कहाँ रुके थे और वहीं से शुरू करता है।"
        )))
        c.addView(heading(tr("Live class", "लाइव कक्षा"), 20f))
        c.addView(body(tr(
            "When a class is live, press Join live class. It is audio only. Live classes need a login.",
            "कक्षा लाइव होने पर लाइव कक्षा से जुड़ें दबाएँ। यह केवल ऑडियो है। लाइव कक्षाओं के लिए लॉगिन चाहिए।"
        )))
        c.addView(heading(tr("Tutorials", "ट्यूटोरियल"), 20f))
        c.addView(body(tr(
            "Tutorials open in the YouTube app, or in your browser if YouTube is not installed.",
            "ट्यूटोरियल YouTube ऐप में खुलते हैं, या YouTube न होने पर ब्राउज़र में।"
        )))
        c.addView(heading(tr("Guest, student and teacher", "अतिथि, छात्र और शिक्षक"), 20f))
        c.addView(body(tr(
            "Guests can read a PDF for one minute, open free tutorials and preview free classes for three minutes. Students and teachers log in for full access. Teachers record or upload audio classes and tutorials and add YouTube links from the Teacher Dashboard. Students can ask a teacher a question by voice inside a class.",
            "अतिथि एक मिनट तक PDF पढ़ सकते हैं, मुफ़्त ट्यूटोरियल खोल सकते हैं और मुफ़्त कक्षाओं का तीन मिनट का प्रीव्यू सुन सकते हैं। छात्र और शिक्षक पूरी पहुँच के लिए लॉगिन करते हैं। शिक्षक अपने डैशबोर्ड से ऑडियो कक्षाएँ और ट्यूटोरियल रिकॉर्ड या अपलोड करते हैं और YouTube लिंक जोड़ते हैं। छात्र कक्षा के अंदर आवाज़ में शिक्षक से सवाल पूछ सकते हैं।"
        )))
        c.addView(heading(tr("TalkBack tips", "TalkBack सुझाव"), 20f))
        c.addView(body(tr(
            "Swipe right or left to move between items and double tap to activate. The three tabs are at the bottom of the screen.",
            "आइटम बदलने के लिए दाएँ या बाएँ स्वाइप करें और चालू करने के लिए दो बार टैप करें। तीनों टैब स्क्रीन के नीचे हैं।"
        )))
        c.addView(heading(tr("Contact and donate", "संपर्क और दान"), 20f))
        c.addView(body(tr(
            "Write your message below, then press Donate Now. WhatsApp opens with it ready to send to $ORGANIZATION.",
            "नीचे अपना संदेश लिखें, फिर अभी दान करें दबाएँ। WhatsApp में $ORGANIZATION को भेजने के लिए संदेश तैयार मिलेगा।"
        )))
        val message = field(tr("Message for WhatsApp", "WhatsApp के लिए संदेश"), multiline = true)
        message.setText(
            tr(
                "Hello $ORGANIZATION, I would like to connect or donate because: ",
                "नमस्ते $ORGANIZATION, मैं जुड़ना या दान करना चाहता हूँ क्योंकि: "
            )
        )
        c.addView(message)
        c.addView(
            bigButton(tr("Donate Now", "अभी दान करें"), tr("Donate Now. Opens WhatsApp", "अभी दान करें। WhatsApp खुलेगा")) {
                val uri = Uri.parse("https://wa.me/$WHATSAPP_NUMBER?text=" + Uri.encode(message.text.toString()))
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (e: ActivityNotFoundException) {
                    toast(tr("WhatsApp or a web browser is needed", "WhatsApp या वेब ब्राउज़र चाहिए"))
                }
            }
        )
    }

    private fun feedback(c: LinearLayout) {
        c.addView(heading(tr("Feedback", "प्रतिक्रिया")))
        c.addView(body(tr(
            "Tell us what works and what does not. You can send it by WhatsApp, email or any app.",
            "बताइए क्या ठीक चलता है और क्या नहीं। आप इसे WhatsApp, ईमेल या किसी भी ऐप से भेज सकते हैं।"
        )))
        val text = field(tr("Type your feedback", "अपनी प्रतिक्रिया लिखें"), multiline = true)
        c.addView(text)
        c.addView(bigButton(tr("Send feedback", "प्रतिक्रिया भेजें")) {
            val message = text.text.toString().trim()
            if (message.isEmpty()) {
                text.error = tr("Please type your feedback first", "पहले अपनी प्रतिक्रिया लिखें")
                return@bigButton
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "$APP_NAME feedback:\n$message")
            }
            startActivity(Intent.createChooser(send, tr("Send feedback", "प्रतिक्रिया भेजें")))
        })
    }
}
