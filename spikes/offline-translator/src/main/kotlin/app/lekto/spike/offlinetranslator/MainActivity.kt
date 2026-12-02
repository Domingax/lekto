package app.lekto.spike.offlinetranslator

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.DocumentsContract
import android.system.Os
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import com.llamatik.core.platform.GenStream
import com.llamatik.core.platform.LlamaBridge
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * PROTOTYPE (issue #368). Throwaway. It measures one thing: whether an on-device
 * translation model is usable on a 6 GB phone, and which prompt shape translates
 * best. Everything is one screen, state lives in memory, and nothing here is
 * meant to survive the answer.
 */
class MainActivity : Activity() {

    private data class Model(val label: String, val fileName: String, val url: String, val kind: String)

    private val models = listOf(
        Model(
            "Hy-MT3-1.8B Q4_K_M · 1,26 Go · 102 langues",
            "Hy-MT3-1.8B-Q4_K_M.gguf",
            "https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/main/Hy-MT3-1.8B-Q4_K_M.gguf",
            "hy",
        ),
        Model(
            "EuroLLM-1.7B Q4_K_M · 1,00 Go · 35 langues",
            "EuroLLM-1.7B-Instruct.Q4_K_M.gguf",
            "https://huggingface.co/mradermacher/EuroLLM-1.7B-Instruct-GGUF/resolve/main/EuroLLM-1.7B-Instruct.Q4_K_M.gguf",
            "euro",
        ),
    )

    private var selected: Model = models[0]
    private var loadedFileName: String? = null
    private var lastLog: String = ""

    @Volatile
    private var busy = false

    private lateinit var status: TextView
    private lateinit var current: TextView
    private lateinit var log: TextView
    private lateinit var selections: EditText
    private lateinit var target: EditText
    private lateinit var radioGroup: RadioGroup
    private var importedPfd: ParcelFileDescriptor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(buildUi())
        refreshStatus()
    }

    // ---------------------------------------------------------------- UI ----

    private fun buildUi(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        root.addView(title("Spike · traducteur hors ligne", 20f, true))
        root.addView(
            text(
                "Mesure : chargement, premier mot, débit, mémoire. " +
                    "Rien n'est envoyé ; ce journal est la seule sortie.",
            ),
        )

        status = text("").apply { setTextIsSelectable(true) }
        root.addView(status)

        radioGroup = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        models.forEachIndexed { index, model ->
            radioGroup.addView(
                RadioButton(this).apply {
                    id = index + 1
                    text = model.label
                    isChecked = index == 0
                    setOnClickListener { selected = model; refreshStatus() }
                },
            )
        }
        root.addView(radioGroup)

        root.addView(row(downloadButton(), loadButton(), unloadButton()))
        root.addView(row(runButton(), stopButton(), shareButton()))
        root.addView(row(importButton(), fileButton()))

        root.addView(label("Langue cible"))
        target = EditText(this).apply { setText("French") }
        root.addView(target)

        root.addView(label("Sélections — une par ligne, « phrase || phrase qui la contient »"))
        selections = EditText(this).apply {
            setText(DEFAULT_SELECTIONS)
            minLines = 6
            gravity = Gravity.TOP
            typeface = Typeface.MONOSPACE
            textSize = 13f
        }
        root.addView(selections)

        root.addView(label("Sortie en cours"))
        current = text("").apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
        }
        root.addView(current)

        log = text("").apply {
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextIsSelectable(true)
        }
        root.addView(log)

        return ScrollView(this).apply { addView(root) }
    }

    private fun downloadButton() = Button(this).apply {
        text = "Télécharger"
        setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            Thread {
                try {
                    download(selected)
                } catch (t: Throwable) {
                    appendLog("téléchargement : ${t.message}")
                } finally {
                    finishWork()
                }
            }.start()
        }
    }

    private fun loadButton() = Button(this).apply {
        text = "Charger"
        setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            Thread {
                try {
                    load(selected)
                } catch (t: Throwable) {
                    appendLog("chargement : ${t.message}")
                } finally {
                    finishWork()
                }
            }.start()
        }
    }

    private fun unloadButton() = Button(this).apply {
        text = "Décharger"
        setOnClickListener {
            if (busy) return@setOnClickListener
            runCatching { LlamaBridge.shutdown() }
            loadedFileName = null
            appendLog("modèle déchargé")
            refreshStatus()
        }
    }

    private fun runButton() = Button(this).apply {
        text = "Lancer les tests"
        setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            Thread {
                try {
                    runAll()
                } catch (t: Throwable) {
                    appendLog("test : ${t.message}")
                } finally {
                    finishWork()
                }
            }.start()
        }
    }

    private fun stopButton() = Button(this).apply {
        text = "Stop"
        setOnClickListener { runCatching { LlamaBridge.nativeCancelGenerate() } }
    }

    private fun shareButton() = Button(this).apply {
        text = "Partager"
        setOnClickListener {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, lastLog)
            }
            startActivity(Intent.createChooser(intent, "Partager le journal"))
        }
    }

    private fun importButton() = Button(this).apply {
        text = "Importer (lire sur place)"
        setOnClickListener { pickModel() }
    }

    /** Control for the import test: the same file, loaded by an ordinary path. */
    private fun fileButton() = Button(this).apply {
        text = "Tester un fichier"
        setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            Thread {
                try {
                    loadPlainFile()
                } catch (t: Throwable) {
                    appendLog("fichier : ${t.message}")
                } finally {
                    finishWork()
                }
            }.start()
        }
    }

    private fun loadPlainFile() {
        val path = File(getExternalFilesDir(null), "spike-test.gguf").absolutePath
        appendLog("fichier : $path")
        LlamaBridge.shutdown()
        LlamaBridge.updateGenerateParams(
            temperature = 0f,
            maxTokens = 64,
            topP = 0.9f,
            topK = 40,
            repeatPenalty = 1.1f,
            contextLength = 512,
            numThreads = 4,
            useMmap = true,
            flashAttention = false,
            batchSize = 128,
            gpuLayers = 0,
        )
        val started = SystemClock.elapsedRealtime()
        val ok = LlamaBridge.initGenerateModel(path)
        appendLog("chargé depuis le chemin : $ok en ${SystemClock.elapsedRealtime() - started} ms")
        if (ok) {
            LlamaBridge.sessionReset()
            val out = StringBuilder()
            LlamaBridge.generateStream(
                "Once upon a time",
                object : GenStream {
                    override fun onDelta(text: String) {
                        out.append(text)
                    }

                    override fun onComplete() = Unit

                    override fun onError(message: String) {
                        out.append(" ERREUR: $message")
                    }
                },
            )
            appendLog("génération : ${out.toString().trim().take(200)}")
        }
    }

    /** Opens the system picker at the test file, then loads it through its descriptor. */
    private fun pickModel() {
        val initial = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Download/spike-test.gguf",
        )
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial)
            },
            PICK_MODEL,
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_MODEL || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val pfd = try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            contentResolver.openFileDescriptor(uri, "r")
        } catch (t: Throwable) {
            appendLog("import : ${t.message}")
            return
        } ?: run {
            appendLog("import : pas de descripteur")
            return
        }
        importedPfd?.close()
        importedPfd = pfd
        val fdPath = "/proc/self/fd/${pfd.fd}"
        appendLog("importé : $uri")
        appendLog("descripteur : $fdPath → ${runCatching { Os.readlink(fdPath) }.getOrNull()}")

        if (busy) return
        busy = true
        Thread {
            try {
                LlamaBridge.shutdown()
                loadedFileName = null
                LlamaBridge.updateGenerateParams(
                    temperature = 0f,
                    maxTokens = 64,
                    topP = 0.9f,
                    topK = 40,
                    repeatPenalty = 1.1f,
                    contextLength = 512,
                    numThreads = 4,
                    useMmap = true,
                    flashAttention = false,
                    batchSize = 128,
                    gpuLayers = 0,
                )
                val started = SystemClock.elapsedRealtime()
                val ok = LlamaBridge.initGenerateModel(fdPath)
                val ms = SystemClock.elapsedRealtime() - started
                appendLog("chargé depuis le descripteur : $ok en $ms ms")
                if (ok) {
                    LlamaBridge.sessionReset()
                    val out = StringBuilder()
                    LlamaBridge.generateStream(
                        "Once upon a time",
                        object : GenStream {
                            override fun onDelta(text: String) {
                                out.append(text)
                            }

                            override fun onComplete() = Unit

                            override fun onError(message: String) {
                                out.append(" ERREUR: $message")
                            }
                        },
                    )
                    appendLog("génération : ${out.toString().trim().take(200)}")
                }
            } catch (t: Throwable) {
                appendLog("import : ${t.message}")
            } finally {
                finishWork()
            }
        }.start()
    }

    // ------------------------------------------------------------- state ----

    private fun refreshStatus() {
        runOnUiThread {
            val installed = File(modelDir(), selected.fileName).let { it.exists() && it.length() > 0 }
            val loaded = loadedFileName == selected.fileName
            status.text = String.format(
                Locale.US,
                "RAM appareil : %.1f Go\nmodèle : %s\nfichier : %s · chargé : %s\n%s",
                deviceRamGb(),
                selected.fileName,
                if (installed) "${File(modelDir(), selected.fileName).length() / 1_048_576} Mo" else "absent",
                if (loaded) "oui" else "non",
                if (busy) "occupé…" else "",
            )
        }
    }

    private fun deviceRamGb(): Double {
        val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem / 1_073_741_824.0
    }

    private fun modelDir(): File = File(filesDir, "models").apply { mkdirs() }

    // ---------------------------------------------------------- download ----

    private fun download(model: Model) {
        val file = File(modelDir(), model.fileName)
        var have = if (file.exists()) file.length() else 0L
        var connection = open(model.url, have)
        var code = connection.responseCode
        if (code == 416) {
            connection.disconnect()
            appendLog("déjà téléchargé : ${file.length() / 1_048_576} Mo")
            appendHash(file)
            refreshStatus()
            return
        }
        if (code == 200 && have > 0) {
            // The server ignored the range: restart from zero rather than corrupt the file.
            have = 0
            connection.disconnect()
            connection = open(model.url, 0)
            code = connection.responseCode
        }
        if (code != 200 && code != 206) throw IllegalStateException("HTTP $code")

        val total = if (connection.contentLengthLong > 0) connection.contentLengthLong + have else -1L
        if (total > 0 && modelDir().usableSpace < total - have) {
            throw IllegalStateException("pas assez d'espace : ${(total - have) / 1_048_576} Mo requis")
        }
        val started = SystemClock.elapsedRealtime()
        var written = have
        var lastShown = have
        FileOutputStream(file, have > 0).use { output ->
            connection.inputStream.use { input ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    written += read
                    if (written - lastShown > 32L * 1_048_576) {
                        lastShown = written
                        postStatus("téléchargé ${written / 1_048_576} Mo / ${total / 1_048_576} Mo")
                    }
                }
            }
        }
        connection.disconnect()
        val seconds = (SystemClock.elapsedRealtime() - started) / 1000.0
        appendLog("téléchargé ${file.length() / 1_048_576} Mo en ${"%.0f".format(seconds)} s")
        appendHash(file)
        refreshStatus()
    }

    private fun open(url: String, from: Long): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "LektoSpike/0.1")
            if (from > 0) setRequestProperty("Range", "bytes=$from-")
        }

    private fun appendHash(file: File) {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        appendLog("SHA-256 ${digest.digest().joinToString("") { "%02x".format(it) }}")
    }

    // -------------------------------------------------------------- load ----

    private fun load(model: Model) {
        val file = File(modelDir(), model.fileName)
        if (!file.exists() || file.length() == 0L) throw IllegalStateException("télécharge d'abord")
        if (loadedFileName == model.fileName) {
            appendLog("déjà chargé")
            return
        }
        postStatus("chargement de ${model.fileName}…")
        runCatching { LlamaBridge.shutdown() }
        LlamaBridge.updateGenerateParams(
            temperature = 0f,
            maxTokens = 128,
            topP = 0.9f,
            topK = 40,
            repeatPenalty = 1.1f,
            contextLength = 4096,
            numThreads = 4,
            useMmap = true,
            flashAttention = false,
            batchSize = 512,
            gpuLayers = 0,
        )
        val started = SystemClock.elapsedRealtime()
        val ok = LlamaBridge.initGenerateModel(file.absolutePath)
        val ms = SystemClock.elapsedRealtime() - started
        if (!ok) throw IllegalStateException("initGenerateModel a échoué")
        loadedFileName = model.fileName
        appendLog("chargé ${model.fileName} en $ms ms")
        refreshStatus()
    }

    // --------------------------------------------------------------- run ----

    private fun runAll() {
        val model = selected
        if (loadedFileName != model.fileName) throw IllegalStateException("charge le modèle d'abord")
        val language = target.text.toString().trim().ifBlank { "French" }
        val lines = selections.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) throw IllegalStateException("aucune sélection")

        post("")
        appendLog("=== ${model.fileName} → $language · ${lines.size} sélections × 4 formulations ===")
        refreshStatus()

        var peakPss = 0
        var ttftSum = 0L
        var ttftCount = 0
        var firstTtft = -1L
        var rateSum = 0.0
        var rateCount = 0
        var acceptable = 0
        var total = 0

        for (line in lines) {
            val parts = line.split("||", limit = 2)
            val phrase = parts[0].trim()
            val sentence = parts.getOrNull(1)?.trim().orEmpty().ifBlank { phrase }
            for (variant in listOf("c", "a", "b", "d")) {
                val prompt = buildPrompt(model, variant, phrase, sentence, language)
                LlamaBridge.sessionReset()
                val started = SystemClock.elapsedRealtime()
                var ttft = -1L
                var deltas = 0
                var failure: String? = null
                val output = StringBuilder()
                var lastUi = 0L

                LlamaBridge.generateStream(
                    prompt,
                    object : GenStream {
                        override fun onDelta(text: String) {
                            if (ttft < 0) ttft = SystemClock.elapsedRealtime() - started
                            deltas++
                            output.append(text)
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastUi > 200) {
                                lastUi = now
                                post(output.toString())
                            }
                        }

                        override fun onComplete() = Unit

                        override fun onError(message: String) {
                            failure = message
                        }
                    },
                )

                val elapsedMs = SystemClock.elapsedRealtime() - started
                val pss = pssMb().also { if (it > peakPss) peakPss = it }
                total++
                if (deltas >= 3 && failure == null) acceptable++
                if (ttft > 0) {
                    ttftSum += ttft
                    ttftCount++
                    if (firstTtft < 0) firstTtft = ttft
                }
                if (elapsedMs > 0) {
                    rateSum += deltas * 1000.0 / elapsedMs
                    rateCount++
                }
                post("")
                appendLog(
                    String.format(
                        Locale.US,
                        "[%s/%s] ttft=%dms total=%dms Δ=%d (%.1f/s) pss=%dMo  « %s »\n  → %s",
                        model.kind,
                        variant,
                        ttft,
                        elapsedMs,
                        deltas,
                        if (elapsedMs > 0) deltas * 1000.0 / elapsedMs else 0.0,
                        pss,
                        phrase,
                        (failure?.let { "ÉCHEC: $it" } ?: output.toString().trim()).replace("\n", " "),
                    ),
                )
            }
        }

        appendLog(
            String.format(
                Locale.US,
                "\n=== bilan ===\npremier ttft=%dms · ttft moyen=%dms · débit moyen=%.1f Δ/s · pic pss=%dMo · lisibles=%d/%d",
                firstTtft,
                if (ttftCount > 0) ttftSum / ttftCount else 0,
                if (rateCount > 0) rateSum / rateCount else 0.0,
                peakPss,
                acceptable,
                total,
            ),
        )
        refreshStatus()
    }

    private fun buildPrompt(model: Model, variant: String, phrase: String, sentence: String, language: String): String {
        val source = when (variant) {
            "a" -> phrase
            "b" -> sentence
            "d" -> "The following sentence is: $sentence\n\n" +
                "Translate only the phrase « $phrase » into $language. " +
                "Output only the translated phrase, without any explanation."
            else -> "Selected phrase: $phrase\nContaining sentence: $sentence"
        }
        return if (model.kind == "hy") {
            "Translate the following text into $language. Note that you should only output the " +
                "translated result without any additional explanation:\n\n$source"
        } else {
            "Translate the following English source text to $language:\nEnglish: $source\n$language: "
        }
    }

    private fun pssMb(): Int {
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        return info.totalPss / 1024
    }

    // ------------------------------------------------------------- post ----

    private fun post(message: String) {
        runOnUiThread { current.text = message }
    }

    private fun postStatus(message: String) {
        runOnUiThread { status.text = message }
    }

    private fun finishWork() {
        busy = false
        runOnUiThread { refreshStatus() }
    }

    private fun appendLog(line: String) {
        runOnUiThread {
            lastLog = if (lastLog.isEmpty()) line else "$lastLog\n$line"
            log.text = lastLog
        }
    }

    private fun text(value: String) = TextView(this).apply {
        text = value
        textSize = 13f
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun title(value: String, size: Float, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 0, 0, dp(8))
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(12), 0, dp(2))
    }

    private fun row(vararg views: Button) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEach { button ->
            button.layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            addView(button)
        }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val PICK_MODEL: Int = 1001

        const val DEFAULT_SELECTIONS: String =
            "ring || He gave her a ring.\n" +
                "bank || We sat on the bank of the river.\n" +
                "run || She had to run the meeting alone.\n" +
                "kind || What kind of book do you want?\n" +
                "to give up || He refused to give up.\n" +
                "by and large || By and large, the experiment succeeded.\n" +
                "a piece of cake || The exam was a piece of cake.\n" +
                "he nodded || He nodded and said nothing.\n" +
                "The rain had stopped by the time we reached the station. || " +
                "The rain had stopped by the time we reached the station.\n" +
                "It was the best of times, it was the worst of times. || " +
                "It was the best of times, it was the worst of times."
    }
}
