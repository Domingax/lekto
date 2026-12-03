package app.lekto.translation

import app.lekto.core.language.readingLanguageName
import app.lekto.core.llm.LlmClient
import app.lekto.core.llm.LlmProviderConfig
import app.lekto.core.llm.LlmSettingsStore
import app.lekto.core.llm.LlmTranslationEvent
import app.lekto.core.llm.LlmTranslationRequest
import app.lekto.core.llm.translationPrompt
import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.OfflineTranslator
import app.lekto.core.offline.TranslationEngine
import app.lekto.core.offline.TranslationEngineStore
import app.lekto.core.offline.withChoice
import app.lekto.core.secret.SecretResult
import app.lekto.core.secret.SecretStore
import app.lekto.settings.ProviderController
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the phrase panel is doing for the selected phrase (issues #89, #371): no
 * engine is wired or usable [NoEngine], the **Offline translator** has no model
 * [NoModel] or cannot run on this phone [BelowMemoryFloor], a translation is
 * loading [Loading] or [Streaming], it finished [Done], or it failed inline
 * [Failed] without interrupting the reading session.
 */
sealed interface PhraseTranslationState {

    /** Neither engine can answer, so the panel offers the shortcut and a link to settings. */
    data object NoEngine : PhraseTranslationState

    /** The **Offline translator** is selected but its model is not installed. */
    data object NoModel : PhraseTranslationState

    /** The **Offline translator**'s model is installed but the phone cannot run it. */
    data object BelowMemoryFloor : PhraseTranslationState

    /** The offline model is being loaded for this translation; no text has arrived yet. */
    data object Loading : PhraseTranslationState

    /** A translation is arriving; [text] is what has streamed in so far. */
    data class Streaming(val text: String) : PhraseTranslationState

    /** The engine finished; [text] is the complete translation. */
    data class Done(val text: String) : PhraseTranslationState

    /** The engine or the network failed; [message] is honest and safe to show inline. */
    data class Failed(val message: AppMessage) : PhraseTranslationState
}

/**
 * What the phrase panel renders (issues #89, #371): the [engine] that answered or
 * was selected, the configured [providerName] when there is one — both the engine
 * that answered and the one the panel can offer as a fallback — and the [state]
 * the translation is in. The **API key** is never here.
 */
data class PhraseTranslationUiState(
    val engine: TranslationEngine? = null,
    val providerName: String? = null,
    val state: PhraseTranslationState = PhraseTranslationState.NoEngine,
)

/**
 * The phrase-translation state holder (issues #89, #371; ADR-0022): it reads the
 * reader's chosen engine and asks exactly one engine to answer — the **Offline
 * translator** from its model file, or the **LLM provider** from its
 * configuration and **API key**. It cancels the stream when the panel closes and
 * releases the offline model only when the reader leaves the book.
 *
 * The [dispatcher] is injected because the transport and the engine load block and
 * a hard-coded one cannot be driven by virtual time (docs/development.md,
 * "Deterministic seams"); the [scope] carries the streaming work.
 */
// One state holder with one branch per engine and state; splitting it would hide the dispatch.
@Suppress("LongParameterList", "TooManyFunctions")
class PhraseTranslationController(
    private val settings: LlmSettingsStore? = null,
    private val secrets: SecretStore? = null,
    private val client: LlmClient? = null,
    private val engineSettings: TranslationEngineStore? = null,
    private val translator: OfflineTranslator? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope,
) {

    private val _state = MutableStateFlow(PhraseTranslationUiState())
    val state: StateFlow<PhraseTranslationUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Bumped for every request so a cancelled job can never overwrite the new one's state. */
    private var token: Int = 0

    /** Whether the offline model is already loaded, so only the first translation says it is loading. */
    private var modelLoaded: Boolean = false

    /** The last request, so the panel's "use your provider" fallback can retry the same phrase. */
    private var lastRequest: Request? = null

    /**
     * Starts streaming a translation of [selection] in the context of [sentence],
     * cancelling any previous stream. The engine stored for this reader answers:
     * the **LLM provider** exactly as before, or the **Offline translator** with
     * the containing sentence. A missing engine is a panel state, never a throw.
     */
    fun translate(selection: String, sentence: String?, targetLanguage: String?) {
        val request = Request(selection, sentence, targetLanguage)
        lastRequest = request
        val run = begin()
        when (engineSettings?.load()?.engine ?: TranslationEngine.PROVIDER) {
            TranslationEngine.PROVIDER -> translateWithProvider(run, request)
            TranslationEngine.OFFLINE -> translateOffline(run, request)
        }
    }

    /** Stops the stream and leaves an honest resting state, with no stale half-answer. */
    fun cancel() {
        begin()
        _state.update { current ->
            if (current.state.isInFlight()) {
                current.copy(state = PhraseTranslationState.Failed(AppMessage.of(TextKey.TRANSLATION_STOPPED)))
            } else {
                current
            }
        }
    }

    /**
     * Switches the reader's choice to the provider and retries the phrase it last
     * could not answer, so the panel's fallback action never lands on a dead end.
     */
    fun useProvider() {
        val store = engineSettings ?: return
        store.save(store.load().withChoice(TranslationEngine.PROVIDER))
        lastRequest?.let { request -> translate(request.selection, request.sentence, request.targetLanguage) }
    }

    /** Stops the stream — the panel closed — without releasing the loaded model. */
    fun dismiss() {
        begin()
        _state.value = PhraseTranslationUiState()
    }

    /** Unloads the offline model — the reader left the book. Idempotent. */
    fun release() {
        begin()
        translator?.release()
        modelLoaded = false
        _state.value = PhraseTranslationUiState()
    }

    /** Cancels any previous stream, invalidates its state writes and starts a new run. */
    private fun begin(): Int {
        token++
        job?.cancel()
        job = null
        return token
    }

    private fun translateWithProvider(run: Int, request: Request) {
        val setup = providerSetup()
        if (setup == null) {
            _state.value = PhraseTranslationUiState(state = PhraseTranslationState.NoEngine)
            return
        }
        val prompt = translationPrompt(request.selection, request.sentence, request.targetLanguage)
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.PROVIDER,
            providerName = setup.config.provider.label,
            state = PhraseTranslationState.Streaming(""),
        )
        job = scope.launch {
            withContext(dispatcher) {
                setup.client.translate(LlmTranslationRequest(setup.config, setup.apiKey, prompt.messages))
                    .collect { event -> if (isCurrent(run)) applyProvider(event) }
            }
            if (isCurrent(run)) complete()
        }
    }

    private fun translateOffline(run: Int, request: Request) {
        val offline = translator
        if (offline == null) {
            _state.value = PhraseTranslationUiState(state = PhraseTranslationState.NoEngine)
            return
        }
        val fallback = providerSetup()?.config?.provider?.label
        when (val availability = offline.availability()) {
            OfflineAvailability.Ready -> startOffline(run, offline, request, fallback)
            OfflineAvailability.NotInstalled -> unavailable(PhraseTranslationState.NoModel, fallback)
            is OfflineAvailability.BelowMemoryFloor -> unavailable(PhraseTranslationState.BelowMemoryFloor, fallback)
            is OfflineAvailability.Unusable -> failed(fallback, availability.reason)
        }
    }

    private fun startOffline(run: Int, offline: OfflineTranslator, request: Request, fallback: String?) {
        val loading = !modelLoaded
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.OFFLINE,
            providerName = fallback,
            state = if (loading) PhraseTranslationState.Loading else PhraseTranslationState.Streaming(""),
        )
        // The port receives the containing sentence; a selection with none has only its own text to translate.
        val sentence = request.sentence?.takeIf { it.isNotBlank() } ?: request.selection
        val language = request.targetLanguage?.takeIf { it.isNotBlank() }?.let(::readingLanguageName).orEmpty()
        val offlineRun = OfflineRun(sentence, language, fallback)
        job = scope.launch {
            val prepared = if (modelLoaded) {
                OfflineAvailability.Ready
            } else {
                withContext(dispatcher) { offline.prepare() }
            }
            if (!isCurrent(run)) return@launch
            when (prepared) {
                OfflineAvailability.Ready -> streamOffline(run, offline, offlineRun)

                OfflineAvailability.NotInstalled -> unavailable(PhraseTranslationState.NoModel, fallback)

                is OfflineAvailability.BelowMemoryFloor -> unavailable(
                    PhraseTranslationState.BelowMemoryFloor,
                    fallback,
                )

                is OfflineAvailability.Unusable -> failed(fallback, prepared.reason)
            }
        }
    }

    private suspend fun streamOffline(run: Int, offline: OfflineTranslator, request: OfflineRun) {
        modelLoaded = true
        _state.update { current ->
            if (current.engine == TranslationEngine.OFFLINE && current.state == PhraseTranslationState.Loading) {
                current.copy(state = PhraseTranslationState.Streaming(""))
            } else {
                current
            }
        }
        withContext(dispatcher) {
            offline.translate(request.sentence, request.language).collect { event ->
                if (isCurrent(run)) applyOffline(event, request.providerName)
            }
        }
        if (isCurrent(run)) complete()
    }

    private fun applyProvider(event: LlmTranslationEvent) {
        when (event) {
            is LlmTranslationEvent.Delta -> append(event.text)

            is LlmTranslationEvent.Failed -> _state.update { current ->
                current.copy(state = PhraseTranslationState.Failed(AppMessage.core(event.message)))
            }
        }
    }

    private fun applyOffline(event: OfflineTranslationEvent, fallback: String?) {
        when (event) {
            is OfflineTranslationEvent.Delta -> append(event.text)

            OfflineTranslationEvent.Completed -> Unit

            is OfflineTranslationEvent.Failed -> {
                if (event.reason != OfflineFailure.Missing) modelLoaded = false
                failed(fallback, event.reason)
            }
        }
    }

    private fun append(text: String) {
        _state.update { current ->
            val streaming = current.state as? PhraseTranslationState.Streaming ?: return@update current
            current.copy(state = PhraseTranslationState.Streaming(streaming.text + text))
        }
    }

    private fun complete() {
        _state.update { current ->
            val streaming = current.state as? PhraseTranslationState.Streaming ?: return@update current
            current.copy(state = PhraseTranslationState.Done(streaming.text))
        }
    }

    private fun unavailable(state: PhraseTranslationState, providerName: String?) {
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.OFFLINE,
            providerName = providerName,
            state = state,
        )
    }

    private fun failed(providerName: String?, reason: OfflineFailure) {
        if (reason == OfflineFailure.Missing) {
            unavailable(PhraseTranslationState.NoModel, providerName)
            return
        }
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.OFFLINE,
            providerName = providerName,
            state = PhraseTranslationState.Failed(failureMessage(reason)),
        )
    }

    private fun providerSetup(): ProviderSetup? {
        val store = settings
        val llm = client
        if (store == null || llm == null) return null
        val config = store.load()
        val provider = config.provider
        val apiKey = (secrets?.get(ProviderController.providerSecretKey(provider)) as? SecretResult.Found)
            ?.value
            .orEmpty()
        val usable = config.isComplete && (apiKey.isNotBlank() || !provider.requiresKey)
        return if (usable) ProviderSetup(config, apiKey, llm) else null
    }

    private fun isCurrent(run: Int): Boolean = run == token

    private data class Request(val selection: String, val sentence: String?, val targetLanguage: String?)

    private data class OfflineRun(val sentence: String, val language: String, val providerName: String?)

    private data class ProviderSetup(val config: LlmProviderConfig, val apiKey: String, val client: LlmClient)
}

/** Whether the panel is waiting on an answer it can still stop. */
private fun PhraseTranslationState.isInFlight(): Boolean =
    this is PhraseTranslationState.Loading || this is PhraseTranslationState.Streaming

/** The panel's honest copy for an offline failure; #372 refines each state's next step. */
private fun failureMessage(reason: OfflineFailure): AppMessage = when (reason) {
    OfflineFailure.Missing -> AppMessage.of(TextKey.OFFLINE_NOT_INSTALLED)
    OfflineFailure.LoadFailed -> AppMessage.of(TextKey.OFFLINE_LOAD_FAILED)
    OfflineFailure.OutOfMemory -> AppMessage.of(TextKey.OFFLINE_OUT_OF_MEMORY)
    OfflineFailure.Corrupt -> AppMessage.of(TextKey.OFFLINE_MODEL_DAMAGED)
    OfflineFailure.Cancelled -> AppMessage.of(TextKey.TRANSLATION_STOPPED)
    OfflineFailure.EngineUnavailable -> AppMessage.of(TextKey.OFFLINE_UNAVAILABLE)
}
