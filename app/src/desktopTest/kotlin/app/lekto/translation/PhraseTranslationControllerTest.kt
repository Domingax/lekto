package app.lekto.translation

import app.lekto.core.llm.LlmClient
import app.lekto.core.llm.LlmConnectionResult
import app.lekto.core.llm.LlmModelsResult
import app.lekto.core.llm.LlmProvider
import app.lekto.core.llm.LlmProviderConfig
import app.lekto.core.llm.LlmTranslationEvent
import app.lekto.core.llm.LlmTranslationRequest
import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import app.lekto.core.offline.OfflineTranslator
import app.lekto.core.offline.TranslationEngine
import app.lekto.core.offline.TranslationEngineSettings
import app.lekto.core.offline.TranslationEngineStore
import app.lekto.settings.ProviderController
import app.lekto.testkit.FakeLlmClient
import app.lekto.testkit.FakeOfflineTranslator
import app.lekto.testkit.InMemoryLlmSettingsStore
import app.lekto.testkit.InMemorySecretStore
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The phrase-translation state holder (issues #89, #371; ADR-0022): reading the
 * active engine — the **Offline translator** or the **LLM provider** — streaming
 * its deltas into the panel, reporting a failure inline, cancelling the stream
 * when the panel closes, and releasing the offline model only when the reader
 * leaves the book. The dispatcher is the test dispatcher, so virtual time drives
 * the asynchronous work and no model file is ever needed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One state holder, one test per behaviour; splitting the class hides it.
class PhraseTranslationControllerTest {

    private val connected = LlmProviderConfig(LlmProvider.ANTHROPIC, "claude-3")

    @Test
    fun `it streams the connected provider's deltas into the panel`() = runTest {
        val client = FakeLlmClient(translation = listOf("La lanterne", " brille"))
        val controller = controller(secrets = keyedSecrets(), client = client)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.Done("La lanterne brille"), controller.state.value.state)
        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertEquals("Anthropic", controller.state.value.providerName)
    }

    @Test
    fun `it sends the selection and its containing sentence to the provider`() = runTest {
        val client = FakeLlmClient()
        val controller = controller(secrets = keyedSecrets(), client = client)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        val request = client.translated.single()
        assertEquals(connected, request.config)
        assertEquals("sk-live-123", request.apiKey)
        val user = request.messages.single { message -> message.role == "user" }
        assertTrue(user.content.contains("the lantern"), "the selection is sent: ${user.content}")
        assertTrue(user.content.contains("The lantern glows."), "the containing sentence is sent: ${user.content}")
    }

    @Test
    fun `without a stored key the panel reports no engine`() = runTest {
        val client = FakeLlmClient()
        val controller = controller(client = client)

        controller.translate("the lantern", null, "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.NoEngine, controller.state.value.state)
        assertTrue(client.translated.isEmpty(), "no request must be sent without a key")
    }

    @Test
    fun `an incomplete configuration reports no engine`() = runTest {
        val client = FakeLlmClient()
        val controller = controller(settings = InMemoryLlmSettingsStore(LlmProviderConfig.DEFAULT), client = client)

        controller.translate("the lantern", null, "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.NoEngine, controller.state.value.state)
        assertTrue(client.translated.isEmpty())
    }

    @Test
    fun `a keyless local provider needs no stored key`() = runTest {
        val client = FakeLlmClient(translation = listOf("bonjour"))
        val settings = InMemoryLlmSettingsStore(LlmProviderConfig(LlmProvider.OLLAMA, "llama3"))
        val controller = controller(settings = settings, client = client)

        controller.translate("the lantern", null, "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.Done("bonjour"), controller.state.value.state)
        assertEquals("", client.translated.single().apiKey)
    }

    @Test
    fun `a provider failure is reported inline`() = runTest {
        val client = FakeLlmClient(translationFailure = LlmConnectionResult.REJECTED_KEY)
        val controller = controller(secrets = keyedSecrets(), client = client)

        controller.translate("the lantern", null, "fr")
        advanceUntilIdle()

        assertEquals(
            PhraseTranslationState.Failed(AppMessage.core(LlmConnectionResult.REJECTED_KEY)),
            controller.state.value.state,
        )
    }

    @Test
    fun `closing the panel cancels the stream`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var cancelled = false
        val client = object : LlmClient {
            override fun testConnection(config: LlmProviderConfig, apiKey: String): LlmConnectionResult =
                LlmConnectionResult.Connected

            override fun listModels(config: LlmProviderConfig, apiKey: String): LlmModelsResult =
                LlmModelsResult.Failed(LlmModelsResult.UNSUPPORTED)

            override fun translate(request: LlmTranslationRequest): Flow<LlmTranslationEvent> = flow {
                try {
                    emit(LlmTranslationEvent.Delta("La lanterne"))
                    gate.await()
                    emit(LlmTranslationEvent.Delta(" brille"))
                } finally {
                    cancelled = true
                }
            }
        }
        val controller = controller(secrets = keyedSecrets(), client = client)

        controller.translate("the lantern", null, "fr")
        advanceUntilIdle()
        assertEquals(PhraseTranslationState.Streaming("La lanterne"), controller.state.value.state)

        controller.dismiss()
        advanceUntilIdle()

        assertTrue(cancelled, "closing the panel must cancel the collecting coroutine")
        assertEquals(PhraseTranslationState.NoEngine, controller.state.value.state)
    }

    @Test
    fun `a fresh selection replaces the previous stream`() = runTest {
        val client = FakeLlmClient(translation = listOf("first"))
        val controller = controller(secrets = keyedSecrets(), client = client)

        controller.translate("one", null, "fr")
        client.translation = listOf("second")
        controller.translate("two", null, "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.Done("second"), controller.state.value.state)
    }

    @Test
    fun `the offline engine receives the containing sentence, not the phrase alone`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("La banque", " est ouverte."))
        val client = FakeLlmClient()
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator, client = client)

        controller.translate("bank", "The bank is open on Sundays.", "fr")
        advanceUntilIdle()

        assertEquals("The bank is open on Sundays." to "French", translator.translations.single())
        assertTrue(client.translated.isEmpty(), "the provider must not answer when the offline engine is chosen")
        assertEquals(PhraseTranslationState.Done("La banque est ouverte."), controller.state.value.state)
        assertEquals(TranslationEngine.OFFLINE, controller.state.value.engine)
    }

    @Test
    fun `the first offline translation shows that the model is loading`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("Bonjour"))
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        assertEquals(PhraseTranslationState.Loading, controller.state.value.state)

        advanceUntilIdle()
        assertEquals(PhraseTranslationState.Done("Bonjour"), controller.state.value.state)
        assertEquals(1, translator.prepares)
    }

    @Test
    fun `later offline translations do not load the model again`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("Bonjour"))
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("one", "One sentence.", "fr")
        advanceUntilIdle()
        controller.translate("two", "Two sentence.", "fr")
        assertEquals(PhraseTranslationState.Streaming(""), controller.state.value.state)

        advanceUntilIdle()
        assertEquals(PhraseTranslationState.Done("Bonjour"), controller.state.value.state)
        assertEquals(1, translator.prepares)
    }

    @Test
    fun `offline without a model reports the missing model and never calls the engine`() = runTest {
        val translator = FakeOfflineTranslator(availability = OfflineAvailability.NotInstalled)
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.NoModel, controller.state.value.state)
        assertEquals(TranslationEngine.OFFLINE, controller.state.value.engine)
        assertEquals(0, translator.prepares)
        assertTrue(translator.translations.isEmpty(), "no model means no engine call")
    }

    @Test
    fun `a phone below the memory floor reports the floor without calling the engine`() = runTest {
        val translator = FakeOfflineTranslator(
            availability = OfflineAvailability.BelowMemoryFloor(6_000_000_000L),
        )
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.BelowMemoryFloor, controller.state.value.state)
        assertEquals(0, translator.prepares)
        assertTrue(translator.translations.isEmpty())
    }

    @Test
    fun `a provider choice never touches the offline engine`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("offline"))
        val client = FakeLlmClient(translation = listOf("provider"))
        val controller = controller(
            engine = TranslationEngine.PROVIDER,
            translator = translator,
            secrets = keyedSecrets(),
            client = client,
        )

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.Done("provider"), controller.state.value.state)
        assertEquals(0, translator.prepares)
        assertTrue(translator.translations.isEmpty())
    }

    @Test
    fun `switching engines mid-session cancels the old stream and the new engine answers`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("hors ligne"))
        translator.gate = CompletableDeferred()
        val store = MemoryEngineStore(TranslationEngine.OFFLINE)
        val client = FakeLlmClient(translation = listOf("provider"))
        val controller = controller(
            engineStore = store,
            translator = translator,
            secrets = keyedSecrets(),
            client = client,
        )

        controller.translate("one", "One sentence.", "fr")
        advanceUntilIdle()
        assertEquals(PhraseTranslationState.Streaming("hors ligne"), controller.state.value.state)

        store.save(TranslationEngineSettings(engine = TranslationEngine.PROVIDER))
        controller.translate("two", "Two sentence.", "fr")
        advanceUntilIdle()

        assertEquals(PhraseTranslationState.Done("provider"), controller.state.value.state)
        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertEquals(1, translator.cancelled)
    }

    @Test
    fun `cancelling an offline stream stops it and leaves no half-answer`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("La lanterne"))
        translator.gate = CompletableDeferred()
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()
        assertEquals(PhraseTranslationState.Streaming("La lanterne"), controller.state.value.state)

        controller.cancel()
        advanceUntilIdle()

        assertEquals(1, translator.cancelled)
        assertEquals(
            PhraseTranslationState.Failed(AppMessage.of(TextKey.TRANSLATION_STOPPED)),
            controller.state.value.state,
        )
    }

    @Test
    fun `an offline load failure is reported inline`() = runTest {
        val translator = FakeOfflineTranslator(
            preparation = OfflineAvailability.Unusable(OfflineFailure.LoadFailed),
        )
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        assertEquals(
            PhraseTranslationState.Failed(AppMessage.of(TextKey.OFFLINE_LOAD_FAILED)),
            controller.state.value.state,
        )
        assertTrue(translator.translations.isEmpty())
    }

    @Test
    fun `an offline stream failure is reported inline`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("La"), failure = OfflineFailure.OutOfMemory)
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()

        assertEquals(
            PhraseTranslationState.Failed(AppMessage.of(TextKey.OFFLINE_OUT_OF_MEMORY)),
            controller.state.value.state,
        )
    }

    @Test
    fun `closing the panel does not release the offline model`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("Bonjour"))
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()
        controller.dismiss()

        assertEquals(0, translator.releases)
    }

    @Test
    fun `leaving the reader releases the offline model`() = runTest {
        val translator = FakeOfflineTranslator(deltas = listOf("Bonjour"))
        val controller = controller(engine = TranslationEngine.OFFLINE, translator = translator)

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()
        controller.release()

        assertEquals(1, translator.releases)
        assertEquals(PhraseTranslationState.NoEngine, controller.state.value.state)
    }

    @Test
    fun `the panel can fall back to a configured provider when the model is missing`() = runTest {
        val translator = FakeOfflineTranslator(availability = OfflineAvailability.NotInstalled)
        val store = MemoryEngineStore(TranslationEngine.OFFLINE)
        val client = FakeLlmClient(translation = listOf("provider"))
        val controller = controller(
            engineStore = store,
            translator = translator,
            secrets = keyedSecrets(),
            client = client,
        )

        controller.translate("the lantern", "The lantern glows.", "fr")
        advanceUntilIdle()
        assertEquals(PhraseTranslationState.NoModel, controller.state.value.state)
        assertEquals("Anthropic", controller.state.value.providerName)

        controller.useProvider()
        advanceUntilIdle()

        assertEquals(TranslationEngine.PROVIDER, store.load().engine)
        assertEquals(PhraseTranslationState.Done("provider"), controller.state.value.state)
        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
    }

    private fun keyedSecrets(): InMemorySecretStore = InMemorySecretStore().apply {
        put(ProviderController.providerSecretKey(LlmProvider.ANTHROPIC), "sk-live-123")
    }

    @Suppress("LongParameterList") // The test's fakes are independent; a bundle would only rename them.
    private fun TestScope.controller(
        settings: InMemoryLlmSettingsStore = InMemoryLlmSettingsStore(connected),
        secrets: InMemorySecretStore = InMemorySecretStore(),
        client: LlmClient = FakeLlmClient(),
        engine: TranslationEngine = TranslationEngine.PROVIDER,
        engineStore: TranslationEngineStore = MemoryEngineStore(engine),
        translator: OfflineTranslator? = null,
    ): PhraseTranslationController = PhraseTranslationController(
        settings = settings,
        secrets = secrets,
        client = client,
        engineSettings = engineStore,
        translator = translator,
        dispatcher = StandardTestDispatcher(testScheduler),
        scope = this,
    )

    /** The in-memory engine choice a test can change between requests. */
    private class MemoryEngineStore(start: TranslationEngine) : TranslationEngineStore {
        private var settings = TranslationEngineSettings(engine = start)

        override fun load(): TranslationEngineSettings = settings

        override fun save(settings: TranslationEngineSettings) {
            this.settings = settings
        }
    }
}
