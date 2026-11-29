package org.safaltakiudaan.udaan

import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingWelcome = false

    private var chunks: List<String> = emptyList()
    private var idx = 0
    private var playing = false

    private lateinit var drawer: DrawerLayout
    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var playBtn: android.widget.Button
    private lateinit var speedLabel: TextView

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadUri(uri, autoplay = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Udaan"
        PDFBoxResourceLoader.init(applicationContext)
        buildUi()
        tts = TextToSpeech(this, this)
        val opened = handleIncoming(intent)
        if (!opened && savedInstanceState == null) startupWelcome()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncoming(intent)
    }

    override fun onResume() { super.onResume(); updateSpeedLabel() }

    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (drawer.isDrawerOpen(GravityCompat.START)) drawer.closeDrawer(GravityCompat.START) else super.onBackPressed()
    }

    // ---------------------------------------------------------------- UI

    private fun buildUi() {
        drawer = DrawerLayout(this)

        status = body("Open a PDF, or paste text below, then press Play.", 18f)
        input = EditText(this).apply {
            hint = "Paste or type text to listen"
            contentDescription = "Text box. Paste or type text to listen."
            textSize = 18f; minLines = 4; gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        playBtn = bigButton("Play", "Play", true) { togglePlay() }.apply { minHeight = dp(88); minimumHeight = dp(88) }
        speedLabel = body("", 18f).apply { gravity = Gravity.CENTER }

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(24)) }
        col.addView(bigButton("Menu", "Show Navigation Drawer") { drawer.openDrawer(GravityCompat.START) })
        col.addView(heading("Udaan"))
        col.addView(bigButton("Open PDF from Storage", "Open PDF from storage") {
            picker.launch(arrayOf("application/pdf", "text/plain"))
        })
        col.addView(input)
        col.addView(bigButton("Read This Text", "Read this text aloud") {
            val t = input.text.toString().trim()
            if (t.isEmpty()) toast("Please paste or type some text first") else loadText(t, true)
        })
        col.addView(status)
        col.addView(row(
            bigButton("Previous", "Previous section", true) { step(-1) },
            playBtn,
            bigButton("Next", "Next section", true) { step(1) }))
        col.addView(row(
            bigButton("Slower", "Decrease speed", true) { changeSpeed(-0.25f) },
            speedLabel.also { it.layoutParams = LinearLayout.LayoutParams(0, MATCH_PARENT, 1f) },
            bigButton("Faster", "Increase speed", true) { changeSpeed(0.25f) }))
        col.addView(row(
            bigButton("Share Text", "Share text", true) { shareText() },
            bigButton("Share Audio", "Share audio", true) { shareAudio() }))

        val main = ScrollView(this).apply { addView(col) }
        drawer.addView(FrameLayout(this).apply { addView(main) }, DrawerLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFFFFFFF.toInt()); setPadding(0, dp(24), 0, 0)
            addView(heading("Menu", 22f))
            addView(bigButton("Settings") { go { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) } })
            addView(bigButton("Help") { info("help") })
            addView(bigButton("Feedback") { info("feedback") })
            addView(bigButton("Travel Mode (Coming Soon)", "Travel Mode, Coming Soon") {
                go {
                    AlertDialog.Builder(this@MainActivity).setTitle("Travel Mode — Coming Soon")
                        .setMessage("Travel Mode — Coming Soon").setPositiveButton("OK", null).show()
                }
            })
            addView(bigButton("Announcements", "Show welcome announcement again") { go { showWelcomeDialog(false) } })
            addView(bigButton("About / Developer") { info("about") })
        }
        drawer.addView(side, DrawerLayout.LayoutParams(dp(300), MATCH_PARENT, Gravity.START))
        setContentView(drawer)
        updateSpeedLabel()
    }

    private fun go(a: () -> Unit) { drawer.closeDrawer(GravityCompat.START); a() }
    private fun info(type: String) = go { startActivity(Intent(this, InfoActivity::class.java).putExtra("type", type)) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun setStatus(s: String) { status.text = s }
    private fun updateStatus() { if (chunks.isNotEmpty()) setStatus("Section ${idx + 1} of ${chunks.size}") }
    private fun updatePlay() { val t = if (playing) "Pause" else "Play"; playBtn.text = t; playBtn.contentDescription = t }
    private fun rate() = prefs().getFloat("rate", 1.0f)
    private fun updateSpeedLabel() { speedLabel.text = "Speed ${"%.2f".format(rate())}x" }

    // ---------------------------------------------------------------- Welcome flow

    private fun startupWelcome() {
        if (prefs().getBoolean("hideWelcome", false)) afterWelcome() else showWelcomeDialog(true)
    }

    private fun showWelcomeDialog(startup: Boolean) {
        val d = AlertDialog.Builder(this)
            .setTitle("Welcome to $FOUNDATION")
            .setMessage("Welcome to $FOUNDATION. Stay here for the latest updates and announcements about our programs, accessible learning resources and community events.")
            .setPositiveButton("OK", null)
            .setNegativeButton("Close", null)
            .setNeutralButton("Don't Show Again") { _, _ -> prefs().edit().putBoolean("hideWelcome", true).apply() }
            .create()
        if (startup) d.setOnDismissListener { afterWelcome() }
        d.show()
    }

    /** Soft chime first, then English TTS announcement. */
    private fun afterWelcome() {
        playChime { speakWelcome() }
    }

    private fun speakWelcome() {
        val t = tts
        if (!ttsReady || t == null) { pendingWelcome = true; return }
        t.setLanguage(Locale.US)
        t.setSpeechRate(1.0f)
        t.speak("Welcome to $FOUNDATION", TextToSpeech.QUEUE_FLUSH, null, "welcome")
    }

    private fun playChime(done: () -> Unit) {
        Thread {
            try {
                val sr = 22050
                val notes = doubleArrayOf(523.25, 659.25, 783.99) // C5 E5 G5
                val per = (sr * 0.35).toInt()
                val data = ShortArray(per * notes.size + sr / 4)
                notes.forEachIndexed { k, f ->
                    for (i in 0 until per) {
                        val env = (1 - exp(-i / 400.0)) * exp(-i / (sr * 0.12))
                        val s = sin(2 * PI * f * i / sr) * env * 0.22 * Short.MAX_VALUE
                        data[k * per + i] = (data[k * per + i] + s).toInt().toShort()
                    }
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC).build()
                track.write(data, 0, data.size)
                track.play()
                Thread.sleep(data.size * 1000L / sr + 100)
                track.release()
            } catch (_: Exception) { }
            runOnUiThread(done)
        }.start()
    }

    // ---------------------------------------------------------------- TTS

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        val t = tts ?: return
        if (!ttsReady) { toast("Text-to-speech is not available on this device"); return }
        t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onError(id: String?) { runOnUiThread { if (id == "syn") toast("Could not create audio") } }
            override fun onDone(id: String?) {
                runOnUiThread {
                    when {
                        id == "syn" -> sharePendingAudio()
                        playing && id == "c$idx" -> {
                            if (idx < chunks.size - 1) { idx++; updateStatus(); speakCurrent() }
                            else { playing = false; updatePlay(); setStatus("Finished reading") }
                        }
                    }
                }
            }
        })
        if (pendingWelcome) { pendingWelcome = false; speakWelcome() }
    }

    private fun applyLanguage(): Boolean {
        val t = tts ?: return false
        val hi = prefs().getString("lang", "en") == "hi"
        val r = t.setLanguage(if (hi) Locale("hi", "IN") else Locale.US)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            toast(if (hi) "Hindi voice not installed. Install it in Text-to-speech settings." else "English voice not available")
            return false
        }
        return true
    }

    private fun speakCurrent() {
        val t = tts ?: return
        if (!ttsReady || chunks.isEmpty()) return
        if (!applyLanguage()) { playing = false; updatePlay(); return }
        t.setSpeechRate(rate())
        playing = true; updatePlay()
        t.speak(chunks[idx], TextToSpeech.QUEUE_FLUSH, null, "c$idx")
    }

    private fun togglePlay() {
        if (chunks.isEmpty()) { toast("Nothing to read yet. Open a PDF or enter text."); return }
        if (playing) { tts?.stop(); playing = false; updatePlay() } else speakCurrent()
    }

    private fun step(d: Int) {
        if (chunks.isEmpty()) { toast("Nothing to read yet"); return }
        val n = (idx + d).coerceIn(0, chunks.size - 1)
        if (n == idx) { toast(if (d > 0) "Last section" else "First section"); return }
        idx = n; updateStatus()
        if (playing) speakCurrent()
    }

    private fun changeSpeed(d: Float) {
        prefs().edit().putFloat("rate", (rate() + d).coerceIn(0.5f, 2.5f)).apply()
        updateSpeedLabel()
        if (playing) speakCurrent()
    }

    // ---------------------------------------------------------------- Loading content

    private fun handleIncoming(i: Intent?): Boolean {
        i ?: return false
        when (i.action) {
            Intent.ACTION_VIEW -> { i.data?.let { loadUri(it, true); return true } }
            Intent.ACTION_SEND -> {
                val stream: Uri? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") i.getParcelableExtra(Intent.EXTRA_STREAM)
                if (stream != null) { loadUri(stream, true); return true }
                i.getStringExtra(Intent.EXTRA_TEXT)?.let { loadText(it, true); return true }
            }
        }
        return false
    }

    private fun loadUri(uri: Uri, autoplay: Boolean) {
        setStatus("Loading, please wait")
        Thread {
            try {
                val type = contentResolver.getType(uri) ?: ""
                val text = if (type.isEmpty() || type.contains("pdf")) {
                    contentResolver.openInputStream(uri)!!.use { PDDocument.load(it).use { d -> PDFTextStripper().getText(d) } }
                } else contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                runOnUiThread {
                    if (text.isBlank()) setStatus("No readable text found. The PDF may be a scanned image.")
                    else loadText(text, autoplay)
                }
            } catch (e: Exception) {
                runOnUiThread { setStatus("Could not open this file") }
            }
        }.start()
    }

    private fun loadText(text: String, autoplay: Boolean) {
        tts?.stop(); playing = false; updatePlay()
        chunks = chunk(text); idx = 0
        setStatus("Loaded ${chunks.size} sections. " + if (autoplay) "Reading now." else "Press Play.")
        if (autoplay) speakCurrent()
    }

    private fun chunk(t: String): List<String> {
        val out = mutableListOf<String>(); val sb = StringBuilder(); val max = 1500
        for (s in t.replace("\r", "").split(Regex("(?<=[.!?।\\n])"))) {
            if (sb.isNotEmpty() && sb.length + s.length > max) { out += sb.toString().trim(); sb.clear() }
            if (s.length > max) s.chunked(max).forEach { out += it } else sb.append(s)
        }
        if (sb.isNotBlank()) out += sb.toString().trim()
        return out.filter { it.isNotBlank() }
    }

    // ---------------------------------------------------------------- Sharing

    private fun shareText() {
        if (chunks.isEmpty()) { toast("Nothing to share yet"); return }
        val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, chunks.joinToString("\n\n").take(200_000)) }
        startActivity(Intent.createChooser(i, "Share text"))
    }

    private var audioFile: File? = null

    private fun shareAudio() {
        val t = tts
        if (chunks.isEmpty() || t == null || !ttsReady) { toast("Nothing to convert yet"); return }
        t.stop(); playing = false; updatePlay()
        if (!applyLanguage()) return
        t.setSpeechRate(rate())
        val dir = File(cacheDir, "audio").apply { mkdirs() }
        val f = File(dir, "udaan_section_${idx + 1}.wav"); audioFile = f
        setStatus("Creating audio for section ${idx + 1}, please wait")
        t.synthesizeToFile(chunks[idx], Bundle(), f, "syn")
    }

    private fun sharePendingAudio() {
        val f = audioFile ?: return
        updateStatus()
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivity(Intent.createChooser(i, "Share audio")) } catch (e: ActivityNotFoundException) { toast("No app to share with") }
    }
}
