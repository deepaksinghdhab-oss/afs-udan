package org.safaltakiudaan.udaan

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/** Reads pasted text, text files and PDFs aloud. The reading language is detected from the text. */
class DocumentFragment : Fragment() {
    private var chunks: List<String> = emptyList()
    private var index = 0
    private var playing = false
    private var pausedInPlace = false
    private var pickerOpen = false
    private var audioFile: File? = null

    private lateinit var prefs: AppPrefs
    private lateinit var statusView: TextView
    private lateinit var playButton: Button
    private lateinit var speedView: TextView
    private lateinit var input: EditText

    private val speech: SpeechEngine? get() = (activity as? MainActivity)?.speech

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickerOpen = false
        if (uri != null) loadUri(uri, false)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        prefs = AppPrefs(ctx)

        statusView = ctx.body(tr("Open a document, or paste text below, then press Play.", "कोई दस्तावेज़ खोलें या नीचे टेक्स्ट पेस्ट करें, फिर चलाएँ दबाएँ।"))
        input = ctx.field(tr("Paste or type text to listen", "सुनने के लिए टेक्स्ट पेस्ट करें या लिखें"), multiline = true)
        playButton = ctx.bigButton(tr("Play", "चलाएँ"), tr("Play", "चलाएँ"), true) { togglePlay() }.apply {
            minHeight = ctx.dp(88)
            minimumHeight = ctx.dp(88)
        }
        speedView = ctx.body("").apply { gravity = Gravity.CENTER }

        val col = ctx.column()
        col.addView(ctx.heading(tr("Document", "दस्तावेज़")))
        col.addView(
            ctx.bigButton(
                tr("Open PDF or text file", "PDF या टेक्स्ट फ़ाइल खोलें"),
                tr("Open a PDF or text file from storage", "स्टोरेज से PDF या टेक्स्ट फ़ाइल खोलें")
            ) { openPicker() }
        )
        col.addView(input)
        col.addView(
            ctx.bigButton(tr("Read this text", "यह टेक्स्ट पढ़ें"), tr("Read the typed text aloud", "लिखा हुआ टेक्स्ट बोलकर पढ़ें")) {
                val text = input.text.toString().trim()
                if (text.isEmpty()) ctx.toast(tr("Please paste or type some text first", "पहले कुछ टेक्स्ट पेस्ट करें या लिखें"))
                else loadText(text, true)
            }
        )
        col.addView(statusView)
        col.addView(
            ctx.row(
                ctx.bigButton(tr("Previous", "पिछला"), tr("Previous section", "पिछला भाग"), true) { step(-1) },
                playButton,
                ctx.bigButton(tr("Next", "अगला"), tr("Next section", "अगला भाग"), true) { step(1) }
            )
        )
        col.addView(ctx.bigButton(tr("Stop", "बंद करें"), tr("Stop reading", "पढ़ना बंद करें")) { stopReading() })
        col.addView(
            ctx.row(
                ctx.bigButton(tr("Slower", "धीमा"), tr("Slower reading speed", "पढ़ने की गति धीमी करें"), true) { changeSpeed(-0.25f) },
                speedView.also { it.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f) },
                ctx.bigButton(tr("Faster", "तेज़"), tr("Faster reading speed", "पढ़ने की गति तेज़ करें"), true) { changeSpeed(0.25f) }
            )
        )
        col.addView(
            ctx.row(
                ctx.bigButton(tr("Share text", "टेक्स्ट साझा करें"), tr("Share the text", "टेक्स्ट साझा करें"), true) { shareText() },
                ctx.bigButton(tr("Share audio", "ऑडियो साझा करें"), tr("Share this section as an audio file", "इस भाग को ऑडियो फ़ाइल के रूप में साझा करें"), true) { shareAudio() }
            )
        )
        updateSpeed()
        return ScrollView(ctx).apply { addView(col) }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        speech?.onDone = { id -> onSpoken(id) }
        speech?.onProblem = { message ->
            playing = false
            pausedInPlace = false
            updatePlay()
            if (isAdded) setStatus(message, true)
        }
        speech?.onNotice = { message ->
            if (isAdded) setStatus(message, true)
        }
    }

    override fun onDestroyView() {
        speech?.stop()
        speech?.onDone = null
        speech?.onProblem = null
        speech?.onNotice = null
        playing = false
        pausedInPlace = false
        super.onDestroyView()
    }

    /** The only place a file picker is opened, and never twice at once. */
    private fun openPicker() {
        if (pickerOpen) return
        pickerOpen = true
        try {
            picker.launch(arrayOf("application/pdf", "text/plain"))
        } catch (e: ActivityNotFoundException) {
            pickerOpen = false
            context?.toast(tr("No file picker is available", "कोई फ़ाइल चुनने वाला ऐप उपलब्ध नहीं है"))
        }
    }

    fun openIncoming(intent: Intent): Boolean {
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { loadUri(it, true); return true }
            Intent.ACTION_SEND -> {
                streamExtra(intent)?.let { loadUri(it, true); return true }
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { loadText(it, true); return true }
            }
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun streamExtra(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_STREAM)

    private fun loadUri(uri: Uri, autoplay: Boolean) {
        val app = context?.applicationContext ?: return
        setStatus(tr("Loading, please wait", "लोड हो रहा है, कृपया प्रतीक्षा करें"))
        Thread {
            val text: String? = try {
                val mime = app.contentResolver.getType(uri).orEmpty()
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    if (mime.startsWith("text")) stream.bufferedReader().readText()
                    else PDDocument.load(stream).use { PDFTextStripper().getText(it) }
                }
            } catch (e: Exception) {
                null
            } catch (e: OutOfMemoryError) {
                null
            }
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                when {
                    text == null -> setStatus(tr("Could not open this file", "यह फ़ाइल नहीं खुल सकी"), true)
                    text.isBlank() -> setStatus(
                        tr(
                            "No readable text found. The PDF may be a scanned image.",
                            "पढ़ने योग्य टेक्स्ट नहीं मिला। यह PDF स्कैन की हुई छवि हो सकती है।"
                        ), true
                    )
                    else -> loadText(text, autoplay)
                }
            }
        }.start()
    }

    private fun loadText(text: String, autoplay: Boolean) {
        speech?.stop()
        playing = false
        pausedInPlace = false
        updatePlay()
        chunks = split(text)
        index = 0
        if (chunks.isEmpty()) {
            setStatus(tr("There is no text to read", "पढ़ने के लिए कोई टेक्स्ट नहीं है"), true)
            return
        }
        val tail = if (autoplay) tr("Reading now.", "अब पढ़ रहे हैं।") else tr("Press Play.", "चलाएँ दबाएँ।")
        setStatus(tr("Loaded ${chunks.size} sections. $tail", "${chunks.size} भाग लोड हुए। $tail"), true)
        if (autoplay) speakCurrent()
    }

    private fun split(text: String): List<String> {
        val max = 1500
        val out = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in text.replace("\r", "").split(Regex("(?<=[.!?।\\n])"))) {
            if (current.isNotEmpty() && current.length + sentence.length > max) {
                out += current.toString().trim()
                current.clear()
            }
            if (sentence.length > max) sentence.chunked(max).forEach { out += it } else current.append(sentence)
        }
        if (current.isNotBlank()) out += current.toString().trim()
        return out.filter { it.isNotBlank() }
    }

    private fun speakCurrent() {
        val engine = speech ?: return
        val text = chunks.getOrNull(index) ?: return
        playing = true
        pausedInPlace = false
        updatePlay()
        engine.speak(text, "c$index", detectLocale(text), prefs.speechRate)
    }

    private fun onSpoken(id: String) {
        if (!isAdded) return
        if (id == "syn") {
            sharePreparedAudio()
            return
        }
        if (playing && id == "c$index") {
            if (index < chunks.size - 1) {
                index++
                showSection()
                speakCurrent()
            } else {
                playing = false
                updatePlay()
                setStatus(tr("Finished reading", "पढ़ना पूरा हुआ"), true)
            }
        }
    }

    private fun togglePlay() {
        if (chunks.isEmpty()) {
            context?.toast(tr("Nothing to read yet. Open a document or enter text.", "अभी पढ़ने को कुछ नहीं है। दस्तावेज़ खोलें या टेक्स्ट लिखें।"))
            return
        }
        val engine = speech ?: return
        when {
            playing -> {
                pausedInPlace = engine.pause()
                playing = false
                updatePlay()
            }
            pausedInPlace && engine.resume() -> {
                pausedInPlace = false
                playing = true
                updatePlay()
            }
            else -> speakCurrent()
        }
    }

    private fun stopReading() {
        speech?.stop()
        playing = false
        pausedInPlace = false
        updatePlay()
        if (chunks.isNotEmpty()) setStatus(tr("Stopped", "बंद किया गया"))
    }

    private fun step(delta: Int) {
        if (chunks.isEmpty()) {
            context?.toast(tr("Nothing to read yet", "अभी पढ़ने को कुछ नहीं है"))
            return
        }
        val target = (index + delta).coerceIn(0, chunks.size - 1)
        if (target == index) {
            context?.toast(if (delta > 0) tr("This is the last section", "यह आख़िरी भाग है") else tr("This is the first section", "यह पहला भाग है"))
            return
        }
        index = target
        showSection()
        if (playing) speakCurrent() else pausedInPlace = false
    }

    private fun changeSpeed(delta: Float) {
        prefs.speechRate = (prefs.speechRate + delta).coerceIn(0.5f, 2.5f)
        updateSpeed()
        speedView.announceForAccessibility(tr("Reading speed ${speedSpoken(prefs.speechRate)}", "पढ़ने की गति ${speedSpoken(prefs.speechRate)}"))
        if (playing) speakCurrent()
    }

    private fun shareText() {
        if (chunks.isEmpty()) {
            context?.toast(tr("Nothing to share yet", "साझा करने के लिए अभी कुछ नहीं है"))
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, chunks.joinToString("\n\n").take(200_000))
        }
        startActivity(Intent.createChooser(send, tr("Share text", "टेक्स्ट साझा करें")))
    }

    private fun shareAudio() {
        val ctx = context ?: return
        val engine = speech ?: return
        val text = chunks.getOrNull(index)
        if (text == null) {
            ctx.toast(tr("Nothing to convert yet", "बदलने के लिए अभी कुछ नहीं है"))
            return
        }
        engine.stop()
        playing = false
        pausedInPlace = false
        updatePlay()
        val dir = File(ctx.cacheDir, "audio").apply { mkdirs() }
        val file = File(dir, "udaan_section_${index + 1}.wav")
        audioFile = file
        setStatus(
            tr("Creating audio for section ${index + 1}, please wait", "भाग ${index + 1} का ऑडियो बन रहा है, कृपया प्रतीक्षा करें"),
            true
        )
        engine.saveToFile(text, file, "syn", detectLocale(text), prefs.speechRate)
    }

    private fun sharePreparedAudio() {
        val ctx = context ?: return
        val file = audioFile ?: return
        showSection()
        try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, tr("Share audio", "ऑडियो साझा करें")))
        } catch (e: ActivityNotFoundException) {
            ctx.toast(tr("No app available to share with", "साझा करने के लिए कोई ऐप उपलब्ध नहीं है"))
        } catch (e: IllegalArgumentException) {
            ctx.toast(tr("Could not share this audio", "यह ऑडियो साझा नहीं हो सका"))
        }
    }

    private fun setStatus(text: String, announce: Boolean = false) {
        statusView.text = text
        if (announce) statusView.announceForAccessibility(text)
    }

    private fun showSection() {
        if (chunks.isNotEmpty()) setStatus(tr("Section ${index + 1} of ${chunks.size}", "भाग ${index + 1} / ${chunks.size}"))
    }

    private fun updatePlay() {
        val label = if (playing) tr("Pause", "रोकें") else tr("Play", "चलाएँ")
        playButton.text = label
        playButton.contentDescription = label
    }

    private fun updateSpeed() {
        speedView.text = tr("Speed ${speedText(prefs.speechRate)}", "गति ${speedText(prefs.speechRate)}")
        speedView.contentDescription = tr("Reading speed ${speedSpoken(prefs.speechRate)}", "पढ़ने की गति ${speedSpoken(prefs.speechRate)}")
    }
}
