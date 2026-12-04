package app.lekto.integrations.offlinetranslation

import app.lekto.core.offline.OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES
import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.offlineTranslationPrompt
import app.lekto.testkit.OfflineTranslatorContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The adapter's mapping, proved against a fake engine: the prompt is built from
 * the containing sentence, the deltas arrive in order and end in one terminal
 * event, a load failure is a value, cancellation reaches the engine, release is
 * idempotent, and a missing file never loads (ticket #369). The fake needs no
 * model and no native library.
 */
@Suppress("InjectDispatcher") // The adapter tests use the real background dispatcher; no UI is involved.
class LlamatikOfflineTranslatorTest {

    @Test
    fun `builds the prompt from the containing sentence, not a phrase`() = runBlocking {
        val engine = FakeEngine(deltas = listOf("Elle s'assit."))
        val sentence = "She sat on the bank and watched the river."

        translator(engine, existingFile()).translate(sentence, "French").toList()

        assertEquals(
            offlineTranslationPrompt(sentence, "French"),
            engine.prompts.single(),
            "the prompt must wrap the whole sentence",
        )
        assertTrue(engine.prompts.single().endsWith(sentence), "the sentence must be the text translated")
    }

    @Test
    fun `streams the deltas in order and completes`() = runBlocking {
        val engine = FakeEngine(deltas = listOf("Elle", " s'assit", " sur la rive."))

        val events = translator(engine, existingFile()).translate("She sat on the bank.", "French").toList()

        assertEquals(
            listOf(
                OfflineTranslationEvent.Delta("Elle"),
                OfflineTranslationEvent.Delta(" s'assit"),
                OfflineTranslationEvent.Delta(" sur la rive."),
                OfflineTranslationEvent.Completed,
            ),
            events,
        )
    }

    @Test
    fun `maps an engine failure to a failed event, never an exception`() = runBlocking {
        val engine = FakeEngine(error = "generate failed")

        val events = translator(engine, existingFile()).translate("She sat on the bank.", "French").toList()

        assertEquals(listOf(OfflineTranslationEvent.Failed(OfflineFailure.LoadFailed)), events)
    }

    @Test
    fun `maps a failed load to a first-class outcome`() {
        val engine = FakeEngine(loadResult = false)

        assertEquals(
            OfflineAvailability.Unusable(OfflineFailure.LoadFailed),
            translator(engine, existingFile()).prepare(),
        )
    }

    @Test
    fun `maps an out-of-memory load to OutOfMemory`() {
        val engine = FakeEngine(loadFailure = OutOfMemoryError("model too large"))

        assertEquals(
            OfflineAvailability.Unusable(OfflineFailure.OutOfMemory),
            translator(engine, existingFile()).prepare(),
        )
    }

    @Test
    fun `a missing model file is not installed and never loads`() {
        val engine = FakeEngine()
        val missing = File(Files.createTempDirectory("lekto-offline").toFile(), "absent.gguf").absolutePath

        val translator = translator(engine, missing)

        assertEquals(OfflineAvailability.NotInstalled, translator.availability())
        assertEquals(OfflineAvailability.NotInstalled, translator.prepare())
        assertEquals(0, engine.loads, "a missing file must not reach the engine")
    }

    @Test
    fun `a device below the memory floor is reported before loading`() {
        val engine = FakeEngine()

        val translator = LlamatikOfflineTranslator(
            engine = engine,
            modelPath = { existingFile() },
            totalMemoryBytes = 4_000_000_000L,
            dispatcher = Dispatchers.Default,
        )

        assertEquals(
            OfflineAvailability.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES),
            translator.availability(),
        )
        assertEquals(0, engine.loads, "the memory floor must not load the model")
    }

    @Test
    fun `cancellation stops generation, keeps the model loaded and release unloads it`() = runBlocking {
        val engine = FakeEngine(deltas = listOf("Elle"), block = true)
        val translator = translator(engine, existingFile())

        val collection = launch(Dispatchers.Default) {
            translator.translate("She sat on the bank.", "French").collect { }
        }
        assertTrue(engine.awaitStarted(), "generation must start before the test cancels")
        collection.cancelAndJoin()

        assertEquals(1, engine.cancels, "cancelling the stream must stop generation")
        assertEquals(0, engine.unloads, "cancellation must keep the model resident until the reader closes")

        translator.release()

        assertEquals(1, engine.unloads, "leaving the reader unloads the model")
    }

    @Test
    fun `release is idempotent`() {
        val engine = FakeEngine()
        val translator = translator(engine, existingFile())

        translator.prepare()
        translator.release()
        translator.release()

        assertEquals(1, engine.loads)
        assertEquals(1, engine.unloads, "the second release must not unload again")
    }

    @Test
    fun `the adapter satisfies the shared port contract`() = runBlocking {
        val contract = OfflineTranslatorContract {
            LlamatikOfflineTranslator(
                engine = FakeEngine(deltas = listOf("Elle")),
                modelPath = { existingFile() },
                totalMemoryBytes = null,
                dispatcher = Dispatchers.Default,
            )
        }

        contract.cases().forEach { case -> case.body() }
        contract.translationCases().forEach { case -> case.body() }
    }

    @Test
    fun `desktop has no engine`() {
        val translator = offlineTranslator(
            modelPath = { existingFile() },
            totalMemoryBytes = null,
            dispatcher = Dispatchers.Default,
        )

        assertEquals(
            OfflineAvailability.Unusable(OfflineFailure.EngineUnavailable),
            translator.availability(),
        )
    }

    private fun translator(engine: FakeEngine, path: String): LlamatikOfflineTranslator = LlamatikOfflineTranslator(
        engine = engine,
        modelPath = { path },
        totalMemoryBytes = null,
        dispatcher = Dispatchers.Default,
    )

    private fun existingFile(): String = Files.createTempFile("lekto-offline", ".gguf").toFile().apply {
        deleteOnExit()
    }.absolutePath
}

/**
 * A fake [Engine] with scripted results. [block] holds [generate] open until
 * [cancel] (or the timeout) so a test can prove cancellation reaches the engine.
 */
private class FakeEngine(
    private val loadResult: Boolean = true,
    private val loadFailure: Throwable? = null,
    private val deltas: List<String> = emptyList(),
    private val error: String? = null,
    private val block: Boolean = false,
) : Engine {

    val prompts: MutableList<String> = mutableListOf()
    var loads: Int = 0
        private set
    var unloads: Int = 0
        private set
    var cancels: Int = 0
        private set

    private val started = CountDownLatch(1)
    private val stopped = CountDownLatch(1)

    override fun load(path: String): Boolean {
        loads++
        loadFailure?.let { failure -> throw failure }
        return loadResult
    }

    override fun generate(prompt: String, onDelta: (String) -> Unit, onError: (String) -> Unit): Boolean {
        prompts += prompt
        started.countDown()
        if (block) stopped.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        deltas.forEach(onDelta)
        return if (error == null) {
            true
        } else {
            onError(error)
            false
        }
    }

    override fun cancel() {
        cancels++
        stopped.countDown()
    }

    override fun unload() {
        unloads++
    }

    fun awaitStarted(): Boolean = started.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)

    private companion object {
        const val TIMEOUT_SECONDS: Long = 10
    }
}
