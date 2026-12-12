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
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.OfflineRunMarker
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.OfflineTranslator
import app.lekto.core.offline.TranslationEngine
import app.lekto.core.offline.TranslationEngineStore
import app.lekto.core.offline.afterModelInstalled
import app.lekto.core.offline.withChoice
import app.lekto.core.secret.SecretResult
import app.lekto.core.secret.SecretStore
import app.lekto.settings.ProviderController
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import app.lekto.text.textKey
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
 * What the phrase panel is doing for the selected phrase (issues #89, #371, #372):
 * no engine is wired or usable [NoEngine], the **Offline translator** has no model
 * [NoModel] or cannot run on this device [BelowMemoryFloor], a translation is
 * loading [Loading], streaming [Streaming], being repaired [Redownloading], it
 * finished [Done], it stopped at the reader's request [Stopped], or the offline
 * model reported a failure with its own next step ([Corrupt], [LoadFailed],
 * [OutOfMemory]). [Failed] is the provider's and the engine-unavailable case;
 * no failure is an exception and none interrupts the reading session.
 */
sealed interface PhraseTranslationState {

    /** Neither engine can answer, so the panel offers the shortcut and a link to settings. */
    data object NoEngine : PhraseTranslationState

    /** The **Offline translator** is selected but its model is not installed. */
    data object NoModel : PhraseTranslationState

    /** The **Offline translator**'s model is installed but the device cannot run it. */
    data object BelowMemoryFloor : PhraseTranslationState

    /** The offline model is being loaded for this translation; no text has arrived yet. */
    data object Loading : PhraseTranslationState

    /** A translation is arriving; [text] is what has streamed in so far. */
    data class Streaming(val text: String) : PhraseTranslationState

    /** The engine finished; [text] is the complete translation. */
    data class Done(val text: String) : PhraseTranslationState

    /** The reader stopped the translation; the panel rests with no stale half-answer. */
    data object Stopped : PhraseTranslationState

    /** The installed model file cannot be used; downloading it again is the next step. */
    data object Corrupt : PhraseTranslationState

    /** The engine produced no answer; the reader can try the phrase again. */
    data object LoadFailed : PhraseTranslationState

    /** The model did not fit in memory, now or on the last run; retrying is the next step. */
    data object OutOfMemory : PhraseTranslationState

    /** A new copy of the model is downloading before the phrase is retried. */
    data object Redownloading : PhraseTranslationState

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
 * Replaces the installed model file when the panel says it is damaged (issue
 * #372). It blocks, so the controller runs it on its own dispatcher; a result the
 * panel has no next step for keeps the damaged state rather than claiming a fix.
 */
fun interface OfflineModelInstall {
    fun install(): OfflineModelState
}

/**
 * The phrase-translation state holder (issues #89, #371, #372; ADR-0022): it
 * reads the reader's chosen engine and asks exactly one engine to answer — the
 * **Offline translator** from its model file, or the **LLM provider** from its
 * configuration and **API key**. It cancels the stream when the panel closes and
 * releases the offline model only when the reader leaves the book.
 *
 * Every offline failure is a first-class panel state with its own next step, and
 * the run marker records a load that never finished, so a model the system kills
 * under memory pressure is reported on the next reader open rather than retried
 * blindly.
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
    private val installer: OfflineModelInstall? = null,
    private val runMarker: OfflineRunMarker? = null,
    private val onEngineChanged: () -> Unit = {},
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

    /** A previous run left the marker set, so the first offline answer must report the memory state. */
    private var uncleanLastRun: Boolean = false

    /**
     * Marks the session boundary: a run that never finished is reported by the
     * next offline answer as the memory state, once, so the reader sees the
     * reason instead of the app reloading the same model in a loop.
     */
    fun readerOpened() {
        scope.launch {
            uncleanLastRun = withContext(dispatcher) { safeMarker { marker -> marker.isUnclean() } } == true
        }
    }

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
        job = scope.launch {
            val engine = withContext(dispatcher) { engineSettings?.load()?.engine ?: TranslationEngine.PROVIDER }
            if (!isCurrent(run)) return@launch
            when (engine) {
                TranslationEngine.PROVIDER -> translateWithProvider(run, request)
                TranslationEngine.OFFLINE -> translateOffline(run, request)
            }
        }
    }

    /** Stops the stream and leaves a neutral resting state, with no stale half-answer. */
    fun cancel() {
        begin()
        clearRun()
        _state.update { current ->
            if (current.state.isInFlight()) {
                current.copy(state = PhraseTranslationState.Stopped)
            } else {
                current
            }
        }
    }

    /** Retries the phrase the panel last showed, so a failed load has a way forward. */
    fun retry() {
        lastRequest?.let { request -> translate(request.selection, request.sentence, request.targetLanguage) }
    }

    /**
     * Downloads the model again, replacing a damaged file, then retries the same
     * phrase once the new file is installed. A failed download keeps the damaged
     * state and its next step rather than pretending the model was repaired.
     */
    fun redownload() {
        val install = installer ?: return
        val request = lastRequest
        val fallback = providerSetup()?.config?.provider?.label
        val run = begin()
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.OFFLINE,
            providerName = fallback,
            state = PhraseTranslationState.Redownloading,
        )
        job = scope.launch {
            val installed = withContext(dispatcher) { install.install() } == OfflineModelState.Installed
            if (!isCurrent(run)) return@launch
            if (!installed || request == null) {
                failed(fallback, OfflineFailure.Corrupt)
                return@launch
            }
            modelLoaded = false
            // Drop any handle the engine still holds on the damaged file before the
            // adapter is asked to load the replacement.
            translator?.release()
            recordInstall()
            onEngineChanged()
            // The retry is a new run; do not cancel the coroutine that just finished
            // the download by handing its own job to begin().
            job = null
            translate(request.selection, request.sentence, request.targetLanguage)
        }
    }

    /**
     * Switches the reader's choice to the provider and retries the phrase it last
     * could not answer, so the panel's fallback action never lands on a dead end.
     */
    fun useProvider() {
        val store = engineSettings ?: return
        scope.launch {
            withContext(dispatcher) { store.save(store.load().withChoice(TranslationEngine.PROVIDER)) }
            onEngineChanged()
            lastRequest?.let { request -> translate(request.selection, request.sentence, request.targetLanguage) }
        }
    }

    /** Stops the stream — the panel closed — without releasing the loaded model. */
    fun dismiss() {
        begin()
        clearRun()
        _state.value = PhraseTranslationUiState()
    }

    /** Unloads the offline model — the reader left the book. Idempotent. */
    fun release() {
        begin()
        translator?.release()
        modelLoaded = false
        uncleanLastRun = false
        clearRun()
        _state.value = PhraseTranslationUiState()
    }

    /** Cancels any previous stream, invalidates its state writes and starts a new run. */
    private fun begin(): Int {
        token++
        job?.cancel()
        job = null
        return token
    }

    private suspend fun translateWithProvider(run: Int, request: Request) {
        val setup = withContext(dispatcher) { providerSetup() }
        if (!isCurrent(run)) return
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

    private suspend fun translateOffline(run: Int, request: Request) {
        val offline = translator
        if (offline == null) {
            _state.value = PhraseTranslationUiState(state = PhraseTranslationState.NoEngine)
            return
        }
        val fallback = withContext(dispatcher) { providerSetup()?.config?.provider?.label }
        if (!isCurrent(run)) return
        if (uncleanLastRun) {
            uncleanLastRun = false
            failed(fallback, OfflineFailure.OutOfMemory)
        } else {
            answerOffline(run, offline, request, fallback)
        }
    }

    /** Asks the port whether it can answer, off the caller's thread, then takes its own branch. */
    private suspend fun answerOffline(run: Int, offline: OfflineTranslator, request: Request, fallback: String?) {
        val availability = withContext(dispatcher) { offline.availability() }
        if (!isCurrent(run)) return
        when (availability) {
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
        // From here until the run ends, a process death leaves the marker set so the
        // next reader open can say what happened instead of loading again blindly.
        job = scope.launch {
            val prepared = withContext(dispatcher) {
                markRun()
                if (modelLoaded) OfflineAvailability.Ready else offline.prepare()
            }
            if (!isCurrent(run)) return@launch
            when (prepared) {
                OfflineAvailability.Ready -> streamOffline(run, offline, offlineRun)

                OfflineAvailability.NotInstalled -> unavailable(PhraseTranslationState.NoModel, fallback)

                is OfflineAvailability.BelowMemoryFloor -> unavailable(
                    PhraseTranslationState.BelowMemoryFloor,
                    fallback,
                )

                // `prepare` only runs once a file exists and the floor is met, so a
                // load failure here is the installed file's own failure (#372).
                is OfflineAvailability.Unusable -> failed(fallback, prepared.reason.onInstalledFile())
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
                current.copy(state = PhraseTranslationState.Failed(AppMessage.of(event.failure.textKey())))
            }
        }
    }

    private fun applyOffline(event: OfflineTranslationEvent, fallback: String?) {
        when (event) {
            is OfflineTranslationEvent.Delta -> append(event.text)

            OfflineTranslationEvent.Completed -> runMarker?.clear()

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
        clearRun()
        _state.update { current ->
            val streaming = current.state as? PhraseTranslationState.Streaming ?: return@update current
            current.copy(state = PhraseTranslationState.Done(streaming.text))
        }
    }

    private fun unavailable(state: PhraseTranslationState, providerName: String?) {
        clearRun()
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.OFFLINE,
            providerName = providerName,
            state = state,
        )
    }

    private fun failed(providerName: String?, reason: OfflineFailure) {
        clearRun()
        _state.value = PhraseTranslationUiState(
            engine = TranslationEngine.OFFLINE,
            providerName = providerName,
            state = offlineFailureState(reason),
        )
    }

    /** A model that was installed successfully once turns the offline choice on, as #370 settled. */
    private suspend fun recordInstall() {
        val store = engineSettings ?: return
        withContext(dispatcher) {
            val stored = store.load()
            val next = stored.afterModelInstalled()
            if (next != stored) store.save(next)
        }
    }

    /** The run marker is a convenience, never a way to fail a translation: a disk error is ignored. */
    private fun markRun() {
        safeMarker { marker -> marker.markUnclean() }
    }

    private fun clearRun() {
        safeMarker { marker -> marker.clear() }
    }

    private fun <T> safeMarker(action: (OfflineRunMarker) -> T): T? {
        val marker = runMarker ?: return null
        return runCatching { action(marker) }.getOrNull()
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

/** The panel's honest state for an offline failure, each with its own next step (#372). */
private fun offlineFailureState(reason: OfflineFailure): PhraseTranslationState = when (reason) {
    OfflineFailure.Missing -> PhraseTranslationState.NoModel
    OfflineFailure.LoadFailed -> PhraseTranslationState.LoadFailed
    OfflineFailure.OutOfMemory -> PhraseTranslationState.OutOfMemory
    OfflineFailure.Corrupt -> PhraseTranslationState.Corrupt
    OfflineFailure.Cancelled -> PhraseTranslationState.Stopped
    OfflineFailure.EngineUnavailable -> PhraseTranslationState.Failed(AppMessage.of(TextKey.OFFLINE_UNAVAILABLE))
}

/**
 * A failure reported while a file is installed and the device clears the floor.
 * The engine could not use the file it has, which is the damaged-model case; the
 * other reasons keep their own next step.
 */
private fun OfflineFailure.onInstalledFile(): OfflineFailure =
    if (this == OfflineFailure.LoadFailed) OfflineFailure.Corrupt else this
