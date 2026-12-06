package app.lekto.settings

import app.lekto.core.llm.LlmConnectionResult
import app.lekto.core.llm.LlmFailure
import app.lekto.core.llm.LlmModelsResult
import app.lekto.core.llm.LlmProvider
import app.lekto.core.llm.LlmProviderConfig
import app.lekto.core.secret.SecretResult
import app.lekto.testkit.FakeLlmClient
import app.lekto.testkit.InMemoryLlmSettingsStore
import app.lekto.testkit.InMemorySecretStore
import app.lekto.text.AppMessage
import app.lekto.text.textKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The LLM provider's state holder (issue #88; ADR-0022): loading the stored
 * configuration, choosing one provider, saving app-privately while the key goes
 * to the **Secret store**, running a connection test off the UI thread, and
 * reporting an honest inline result. The dispatcher is the test dispatcher, so
 * the asynchronous test is driven by virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One state holder, one test per behaviour; splitting the class hides it.
class ProviderControllerTest {

    private fun key(provider: LlmProvider): String = ProviderController.providerSecretKey(provider)

    @Test
    fun `it loads the stored configuration and reports it available`() = runTest {
        val settings = InMemoryLlmSettingsStore(LlmProviderConfig(LlmProvider.ANTHROPIC, "claude-3"))
        val controller = controller(settings = settings)

        assertTrue(controller.state.value.available)
        assertEquals(LlmProviderConfig(LlmProvider.ANTHROPIC, "claude-3"), controller.state.value.config)
    }

    @Test
    fun `an unconfigured store starts on the default preset with no model`() = runTest {
        val controller = controller()

        assertEquals(LlmProviderConfig.DEFAULT, controller.state.value.config)
        assertFalse(controller.state.value.hasStoredKey)
        assertFalse(controller.state.value.providerChosen)
    }

    @Test
    fun `it offers only the presets the platform wires`() = runTest {
        val androidPresets = LlmProvider.entries - LlmProvider.OLLAMA
        val controller = controller(providers = androidPresets)

        assertEquals(androidPresets, controller.state.value.providers)
    }

    @Test
    fun `connecting persists the configuration and stores the key after the provider answers`() = runTest {
        val settings = InMemoryLlmSettingsStore()
        val secrets = InMemorySecretStore()
        val controller = controller(settings = settings, secrets = secrets)

        controller.selectProvider(LlmProvider.OPENAI)
        controller.setModel("gpt-4o-mini")
        controller.connect("sk-live-123")
        advanceUntilIdle()

        assertEquals(LlmProviderConfig(LlmProvider.OPENAI, "gpt-4o-mini"), settings.load())
        assertEquals(SecretResult.Found("sk-live-123"), secrets.get(key(LlmProvider.OPENAI)))
        assertTrue(controller.state.value.hasStoredKey)
        assertEquals(ProviderResult.Success(ProviderController.CONNECTED), controller.state.value.result)
    }

    @Test
    fun `choosing a provider and editing the model or base URL write at once`() = runTest {
        val settings = InMemoryLlmSettingsStore()
        val controller = controller(settings = settings)

        // Reversible choices apply on change; only the key waits for Connection (issue #213).
        controller.selectProvider(LlmProvider.OPENAI)
        assertEquals(LlmProviderConfig(LlmProvider.OPENAI, ""), settings.load())

        controller.setModel("gpt-4o-mini")
        assertEquals(LlmProviderConfig(LlmProvider.OPENAI, "gpt-4o-mini"), settings.load())

        controller.setBaseUrl("https://example.test/v1")
        assertEquals("https://example.test/v1", settings.load().customBaseUrl)

        controller.selectProvider(LlmProvider.CUSTOM)
        assertEquals(LlmProvider.CUSTOM, settings.load().provider)
    }

    @Test
    fun `connecting with no key typed leaves the stored key in place`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-existing")
        val controller = controller(secrets = secrets)

        controller.connect("")
        advanceUntilIdle()

        assertEquals(SecretResult.Found("sk-existing"), secrets.get(key(LlmProvider.OPENAI)))
        assertTrue(controller.state.value.hasStoredKey)
    }

    @Test
    fun `connecting reports an unavailable secret store inline`() = runTest {
        val controller = controller(secrets = InMemorySecretStore(available = false))

        controller.connect("sk-live-123")
        advanceUntilIdle()

        assertEquals(
            ProviderResult.Failure(AppMessage.of(SecretResult.Unavailable.textKey())),
            controller.state.value.result,
        )
        assertFalse(controller.state.value.hasStoredKey)
    }

    @Test
    fun `connecting uses the stored key when the field is empty`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-stored")
        val client = FakeLlmClient()
        val controller = controller(secrets = secrets, client = client)

        controller.connect("")
        advanceUntilIdle()

        assertEquals("sk-stored", client.tested.single().second)
        assertEquals(ProviderResult.Success(ProviderController.CONNECTED), controller.state.value.result)
    }

    @Test
    fun `connecting prefers a freshly typed key and stores it`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-stored")
        val client = FakeLlmClient()
        val controller = controller(secrets = secrets, client = client)

        controller.connect("sk-typed")
        advanceUntilIdle()

        assertEquals("sk-typed", client.tested.single().second)
        assertEquals(SecretResult.Found("sk-typed"), secrets.get(key(LlmProvider.OPENAI)))
    }

    @Test
    fun `a failed connection is reported inline and stores nothing`() = runTest {
        val secrets = InMemorySecretStore()
        val client = FakeLlmClient(LlmConnectionResult.Failed(LlmFailure.RejectedKey))
        val controller = controller(secrets = secrets, client = client)

        controller.connect("sk-wrong")
        advanceUntilIdle()

        assertEquals(
            ProviderResult.Failure(AppMessage.of(LlmFailure.RejectedKey.textKey())),
            controller.state.value.result,
        )
        assertEquals(SecretResult.Absent, secrets.get(key(LlmProvider.OPENAI)))
        assertFalse(controller.state.value.testing)
    }

    @Test
    fun `each provider has its own key slot, so switching reports the right presence`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-openai")
        val controller = controller(secrets = secrets)

        assertTrue(controller.state.value.hasStoredKey)

        controller.selectProvider(LlmProvider.ANTHROPIC)

        assertFalse(controller.state.value.hasStoredKey)
        assertEquals(LlmProvider.ANTHROPIC, controller.state.value.config.provider)
    }

    @Test
    fun `switching provider clears the previous provider's model`() = runTest {
        val controller = controller()
        controller.setModel("gpt-4o-mini")

        controller.selectProvider(LlmProvider.ANTHROPIC)

        assertEquals("", controller.state.value.config.model)
    }

    @Test
    fun `a custom base URL is kept for the next time Custom is chosen`() = runTest {
        val controller = controller()
        controller.selectProvider(LlmProvider.CUSTOM)
        controller.setBaseUrl("https://example.test/v1")

        controller.selectProvider(LlmProvider.OPENAI)
        controller.selectProvider(LlmProvider.CUSTOM)

        assertEquals("https://example.test/v1", controller.state.value.config.customBaseUrl)
    }

    @Test
    fun `removing the key deletes it from the secret store`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-openai")
        val controller = controller(secrets = secrets)

        controller.removeKey()

        assertEquals(SecretResult.Absent, secrets.get(key(LlmProvider.OPENAI)))
        assertFalse(controller.state.value.hasStoredKey)
    }

    @Test
    fun `removing a key reports an unavailable secret store rather than claiming success`() = runTest {
        val secrets = InMemorySecretStore(available = false)
        val controller = controller(secrets = secrets)

        controller.removeKey()

        assertEquals(
            ProviderResult.Failure(AppMessage.of(SecretResult.Unavailable.textKey())),
            controller.state.value.result,
        )
    }

    @Test
    fun `the controller state never carries the API key`() = runTest {
        val controller = controller()

        controller.connect("sk-top-secret")
        advanceUntilIdle()

        assertFalse(controller.state.value.toString().contains("sk-top-secret"))
        assertNotNull(controller.state.value.result)
    }

    @Test
    fun `loading the models stores the list the provider offered`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("gpt-4o-mini", "gpt-4o")))
        val controller = controller(client = client)

        controller.loadModels("sk-typed")
        advanceUntilIdle()

        assertEquals(listOf("gpt-4o-mini", "gpt-4o"), controller.state.value.models)
        assertFalse(controller.state.value.loadingModels)
    }

    @Test
    fun `loading the models uses the stored key when the field is empty`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-stored")
        val client = FakeLlmClient()
        val controller = controller(secrets = secrets, client = client)

        controller.loadModels("")
        advanceUntilIdle()

        assertEquals("sk-stored", client.listed.single().second)
    }

    @Test
    fun `loading the models prefers a freshly typed key over the stored one`() = runTest {
        val secrets = InMemorySecretStore()
        secrets.put(key(LlmProvider.OPENAI), "sk-stored")
        val client = FakeLlmClient()
        val controller = controller(secrets = secrets, client = client)

        controller.loadModels("sk-typed")
        advanceUntilIdle()

        assertEquals("sk-typed", client.listed.single().second)
    }

    @Test
    fun `a failed model list is reported inline and stores no list`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Failed(LlmFailure.Unsupported))
        val controller = controller(client = client)

        controller.loadModels("sk-typed")
        advanceUntilIdle()

        assertEquals(
            ProviderResult.Failure(AppMessage.of(LlmFailure.Unsupported.textKey())),
            controller.state.value.result,
        )
        assertTrue(controller.state.value.models.isEmpty())
        assertFalse(controller.state.value.loadingModels)
    }

    @Test
    fun `a missing key is a discreet hint, not an inline failure`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Failed(LlmFailure.MissingKey))
        val controller = controller(client = client)

        controller.loadModels("")
        advanceUntilIdle()

        assertNull(controller.state.value.result)
        assertEquals(AppMessage.of(LlmFailure.MissingKey.textKey()), controller.state.value.modelsHint)
        assertTrue(controller.state.value.models.isEmpty())
    }

    @Test
    fun `choosing a provider stays quiet when the model list cannot load`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Failed(LlmFailure.Unsupported))
        val controller = controller(client = client)

        controller.selectProvider(LlmProvider.OPENAI)
        advanceUntilIdle()

        assertNull(controller.state.value.result)
        assertNull(controller.state.value.modelsHint)
        assertTrue(controller.state.value.models.isEmpty())
    }

    @Test
    fun `switching provider clears the previous provider's model list`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("gpt-4o-mini")))
        val controller = controller(client = client)
        controller.loadModels("sk-typed")
        advanceUntilIdle()

        controller.selectProvider(LlmProvider.ANTHROPIC)

        // Cleared synchronously on the switch; the new list loads on its own.
        assertTrue(controller.state.value.models.isEmpty())
        assertTrue(controller.state.value.providerChosen)
    }

    @Test
    fun `choosing a provider loads its models automatically`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("gpt-4o-mini")))
        val controller = controller(client = client)

        controller.selectProvider(LlmProvider.OPENAI)
        advanceUntilIdle()

        assertEquals(listOf("gpt-4o-mini"), controller.state.value.models)
        assertEquals(LlmProvider.OPENAI, controller.state.value.selectedProvider)
    }

    @Test
    fun `an unchosen provider has no selected provider`() = runTest {
        val controller = controller()

        assertNull(controller.state.value.selectedProvider)
    }

    @Test
    fun `the controller state never carries the API key when listing`() = runTest {
        val controller = controller(client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("m"))))

        controller.loadModels("sk-top-secret")
        advanceUntilIdle()

        assertFalse(controller.state.value.toString().contains("sk-top-secret"))
    }

    @Test
    fun `a model list that arrives after the provider changed is dropped`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("openai-model")))
        val controller = controller(client = client)

        controller.loadModels("sk-typed")
        controller.selectProvider(LlmProvider.ANTHROPIC)
        advanceUntilIdle()

        assertTrue(controller.state.value.models.isEmpty())
        assertFalse(controller.state.value.loadingModels)
    }

    @Test
    fun `a failed model list clears any previous list`() = runTest {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("gpt-4o-mini")))
        val controller = controller(client = client)
        controller.loadModels("sk-typed")
        advanceUntilIdle()
        assertEquals(listOf("gpt-4o-mini"), controller.state.value.models)

        client.models = LlmModelsResult.Failed(LlmFailure.Unsupported)
        controller.loadModels("sk-typed")
        advanceUntilIdle()

        assertTrue(controller.state.value.models.isEmpty())
        assertEquals(
            ProviderResult.Failure(AppMessage.of(LlmFailure.Unsupported.textKey())),
            controller.state.value.result,
        )
    }

    private fun TestScope.controller(
        settings: InMemoryLlmSettingsStore = InMemoryLlmSettingsStore(),
        secrets: InMemorySecretStore = InMemorySecretStore(),
        client: FakeLlmClient = FakeLlmClient(),
        providers: List<LlmProvider> = LlmProvider.entries,
    ): ProviderController = ProviderController(
        settings = settings,
        secrets = secrets,
        client = client,
        providers = providers,
        dispatcher = StandardTestDispatcher(testScheduler),
        scope = this,
    )
}
