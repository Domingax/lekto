package app.lekto.offline

import android.app.Activity
import android.app.ActivityManager
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.OfflineTranslator
import app.lekto.integrations.offlinetranslation.offlineTranslator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * The ticket #369 debug entry: a standalone screen, declared only in the debug
 * manifest, that loads a hand-placed model file and shows the streamed
 * translation of one hardcoded sentence. It proves the real engine on a device;
 * it is not the shipped UI and the reader never reaches it.
 *
 * The model path defaults to the app's external files directory, where a
 * developer can push the GGUF with `adb push`, and stays editable so a file
 * anywhere on the device can be tried.
 */
class OfflineTranslatorDebugActivity : Activity() {

    @Suppress("InjectDispatcher") // The debug entry is a composition root; a real dispatcher belongs here.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var translator: OfflineTranslator? = null

    private lateinit var path: EditText
    private lateinit var status: TextView
    private lateinit var answer: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildScreen())
    }

    override fun onDestroy() {
        job?.cancel()
        translator?.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun buildScreen(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(PADDING, PADDING, PADDING, PADDING)
        }
        root.addView(label("Offline translator debug entry"))
        root.addView(label("Model file (GGUF)"))
        path = EditText(this).apply {
            setText(defaultModelPath())
            setSingleLine(false)
        }
        root.addView(path, field())
        root.addView(label("Sentence: $SENTENCE"))
        root.addView(label("Target language: $TARGET_LANGUAGE"))

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(
            Button(this).apply {
                text = "Translate"
                setOnClickListener { startTranslation() }
            },
            field(),
        )
        actions.addView(
            Button(this).apply {
                text = "Stop"
                setOnClickListener {
                    job?.cancel()
                    status.text = "Cancelled."
                }
            },
            field(),
        )
        root.addView(actions, field())

        status = label("Idle. Place the model file, then Translate.")
        root.addView(status)
        answer = label("").apply { setTextIsSelectable(true) }
        root.addView(answer)

        return ScrollView(this).apply { addView(root) }
    }

    private fun startTranslation() {
        job?.cancel()
        translator?.release()
        val modelPath = path.text.toString().trim()
        val language = TARGET_LANGUAGE
        val totalMemoryBytes = totalMemoryBytes()
        val translator = offlineTranslator(
            modelPath = { modelPath },
            totalMemoryBytes = totalMemoryBytes,
        )
        this.translator = translator

        job = scope.launch { streamTranslation(translator, language) }
    }

    private suspend fun streamTranslation(translator: OfflineTranslator, language: String) {
        show { status.text = "Checking the model file…" }
        val availability = translator.availability()
        if (availability != OfflineAvailability.Ready) {
            show { status.text = unavailableMessage(availability) }
            return
        }

        show { status.text = "Loading the model…" }
        val prepared = translator.prepare()
        if (prepared != OfflineAvailability.Ready) {
            show { status.text = unavailableMessage(prepared) }
            return
        }

        show { status.text = "Translating…" }
        show { answer.text = "" }
        val streamed = StringBuilder()
        translator.translate(SENTENCE, language).collect { event ->
            when (event) {
                is OfflineTranslationEvent.Delta -> {
                    streamed.append(event.text)
                    show { answer.text = streamed.toString() }
                }

                OfflineTranslationEvent.Completed -> show { status.text = "Done." }

                is OfflineTranslationEvent.Failed -> show {
                    status.text = "Failed: ${event.reason}."
                }
            }
        }
    }

    private fun unavailableMessage(availability: OfflineAvailability): String = when (availability) {
        OfflineAvailability.Ready -> "Ready."
        OfflineAvailability.NotInstalled -> "No model file at that path."
        is OfflineAvailability.BelowMemoryFloor -> "This device is below the memory floor."
        is OfflineAvailability.Unusable -> "Unusable: ${availability.reason}."
    }

    private fun totalMemoryBytes(): Long {
        val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return info.totalMem
    }

    private fun defaultModelPath(): String = File(getExternalFilesDir(null) ?: filesDir, MODEL_FILE_NAME).absolutePath

    private fun label(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = TEXT_SIZE_SP
    }

    private fun field(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = PADDING / 2 }

    private fun show(block: () -> Unit) {
        runOnUiThread(block)
    }

    private companion object {
        const val MODEL_FILE_NAME: String = "Hy-MT3-1.8B-Q4_K_M.gguf"
        const val SENTENCE: String = "She sat on the bank and watched the river."
        const val TARGET_LANGUAGE: String = "French"
        const val PADDING: Int = 24
        const val TEXT_SIZE_SP: Float = 16f
    }
}
