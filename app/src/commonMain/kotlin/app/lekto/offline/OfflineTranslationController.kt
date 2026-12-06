package app.lekto.offline

import app.lekto.core.offline.OfflineDownloadProgress
import app.lekto.core.offline.OfflineModel
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.OfflineModels
import app.lekto.core.offline.TranslationEngine
import app.lekto.core.offline.TranslationEngineSettings
import app.lekto.core.offline.afterModelInstalled
import app.lekto.core.offline.afterModelRemoved
import app.lekto.core.offline.withChoice
import app.lekto.platform.OfflineTranslationServices
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the **Translation** screen and its Settings row render (issue #370; spec
 * #367): the engine choice, the model's seven-state card, and the download
 * progress while one runs. [loaded] is false until the stored choice and the
 * installed file have been read, so the index never flashes a default it is about
 * to replace.
 */
data class TranslationUiState(
    val available: Boolean = false,
    val loaded: Boolean = false,
    val engine: TranslationEngine = TranslationEngine.PROVIDER,
    val model: OfflineModel = OfflineModels.SHIPPED,
    val modelState: OfflineModelState = OfflineModelState.NotDownloaded,
    /** The catalogue version that produced the installed weights, or `null` before a marked install. */
    val installedVersion: String? = null,
    val progress: OfflineDownloadProgress? = null,
    /** Whether a provider is configured, so deleting the model can hand answering back to it. */
    val providerConfigured: Boolean = false,
    /** The configured provider's display name, when there is one, for the screen's summary. */
    val providerLabel: String? = null,
    /** The configured provider's model, when there is one, for the screen's summary. */
    val providerModel: String? = null,
) {

    /** A model installed from an older catalogue entry than the one now published. */
    val updateAvailable: Boolean
        get() = modelState == OfflineModelState.Installed &&
            installedVersion != null && installedVersion != model.version
}

/**
 * What the app knows about the reader's provider when it changes (issues #370,
 * #377): whether one can answer, and the name and model the **Translation**
 * screen summarises. It is not the provider's configuration and never its key.
 */
data class TranslationProviderStatus(
    val configured: Boolean = false,
    val label: String? = null,
    val model: String? = null,
)

/**
 * The **Offline translator**'s settings state holder (issue #370): it reads the
 * engine choice and the model's installed state, installs the model off the UI
 * thread with visible progress, removes it, and applies the two rules that make
 * the choice honest — a first install selects the offline engine unless the
 * reader chose otherwise, and deleting the model falls back to a configured
 * provider only.
 *
 * It owns no **API key** and never reads one: [providerConfigured] is the app's
 * answer, so the screen decides copy and fallback without touching a secret.
 */
class OfflineTranslationController(
    private val services: OfflineTranslationServices?,
    private val providerConfigured: () -> Boolean,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
) {

    private val _state = MutableStateFlow(
        TranslationUiState(available = services != null, providerConfigured = providerConfigured()),
    )

    /** The screen's one state. */
    val state: StateFlow<TranslationUiState> = _state.asStateFlow()

    /** Set while an install or a removal runs, so a second tap cannot start a second one. */
    private var working: Boolean = false

    /**
     * Reads the stored choice and the installed file's state, off the UI thread.
     * [reloadManifest] also fetches the published catalogue, which the **Translation**
     * screen does when it opens; the app's launch read stays a cheap status check.
     */
    fun refresh(reloadManifest: Boolean = false) {
        val wired = services ?: return
        scope.launch { refreshFrom(wired, reloadManifest) }
    }

    private suspend fun refreshFrom(wired: OfflineTranslationServices, reloadManifest: Boolean) {
        if (reloadManifest) withContext(dispatcher) { wired.catalog?.reload() }
        val snapshot = withContext(dispatcher) {
            RefreshSnapshot(
                settings = wired.engineSettings.load(),
                model = wired.models.currentModel,
                modelState = wired.models.status(),
                installedVersion = wired.models.installedVersion(),
            )
        }
        _state.update { current -> current.refreshed(snapshot, working, providerConfigured()) }
    }

    /** Downloads and installs the model, reporting progress and the outcome as the card's state. */
    fun install() {
        val wired = services ?: return
        if (working) return
        working = true
        val model = wired.models.currentModel
        _state.update { current ->
            current.copy(
                modelState = OfflineModelState.Downloading,
                progress = OfflineDownloadProgress.Downloading(0, model.sizeBytes),
            )
        }
        scope.launch {
            try {
                val result = withContext(dispatcher) {
                    wired.models.install { progress -> _state.update { current -> current.report(progress) } }
                }
                applyInstalled(wired, result)
            } finally {
                working = false
            }
        }
    }

    /** Picks an engine for this reader; a model-less offline choice and a keyless provider are refused. */
    fun choose(engine: TranslationEngine) {
        val wired = services ?: return
        if (!canChoose(engine)) return
        scope.launch {
            val settings = withContext(dispatcher) {
                wired.engineSettings.load().withChoice(engine).also(wired.engineSettings::save)
            }
            _state.update { state -> state.copy(engine = settings.engine) }
        }
    }

    /** The two choices the screen cannot honestly offer yet: no model, or no provider. */
    private fun canChoose(engine: TranslationEngine): Boolean {
        val current = _state.value
        return when (engine) {
            TranslationEngine.OFFLINE -> current.modelState == OfflineModelState.Installed
            TranslationEngine.PROVIDER -> current.providerConfigured
        }
    }

    /** Deletes the model and applies the fallback rule, off the UI thread. */
    fun remove() {
        val wired = services ?: return
        if (working) return
        working = true
        scope.launch {
            try {
                val removed = withContext(dispatcher) { wired.models.remove() }
                val settings = withContext(dispatcher) {
                    val stored = wired.engineSettings.load()
                    val next = stored.afterModelRemoved(providerConfigured())
                    if (next != stored) wired.engineSettings.save(next)
                    next
                }
                _state.update { current ->
                    current.copy(
                        engine = settings.engine,
                        modelState = removed,
                        installedVersion = null,
                        progress = null,
                        providerConfigured = providerConfigured(),
                    )
                }
            } finally {
                working = false
            }
        }
    }

    /**
     * The app reports whether a provider is configured, and its name and model
     * for the screen's summary (issue #377). Losing the provider while it was the
     * stored answer hands the choice back to an installed offline model; when no
     * model is installed the stored provider choice stays and no engine is active.
     */
    fun setProviderStatus(status: TranslationProviderStatus) {
        _state.update { current ->
            current.copy(
                providerConfigured = status.configured,
                providerLabel = status.label,
                providerModel = status.model,
            )
        }
        if (!status.configured) fallBackFromProvider()
    }

    /** The app reports whether a provider is configured, keeping the summary unchanged. */
    fun setProviderConfigured(configured: Boolean) {
        setProviderStatus(TranslationProviderStatus(configured = configured))
    }

    /** Hands a lost provider's choice to the installed offline model, never to a missing one. */
    private fun fallBackFromProvider() {
        val wired = services ?: return
        scope.launch {
            val next = withContext(dispatcher) {
                val stored = wired.engineSettings.load()
                if (stored.engine == TranslationEngine.PROVIDER &&
                    wired.models.status() == OfflineModelState.Installed
                ) {
                    stored.copy(engine = TranslationEngine.OFFLINE).also(wired.engineSettings::save)
                } else {
                    stored
                }
            }
            _state.update { current -> current.copy(engine = next.engine) }
        }
    }

    /** The install outcome, plus the first-install preselect when the model landed. */
    private suspend fun applyInstalled(wired: OfflineTranslationServices, result: OfflineModelState) {
        val engine = if (result == OfflineModelState.Installed) {
            withContext(dispatcher) {
                val stored = wired.engineSettings.load()
                val next = stored.afterModelInstalled()
                if (next != stored) wired.engineSettings.save(next)
                next.engine
            }
        } else {
            _state.value.engine
        }
        val installedVersion = withContext(dispatcher) { wired.models.installedVersion() }
        _state.update { current ->
            current.copy(
                engine = engine,
                model = wired.models.currentModel,
                modelState = result,
                installedVersion = installedVersion,
                progress = null,
                providerConfigured = providerConfigured(),
            )
        }
    }
}

/** What one read of the stored choice and the installed file found. */
private data class RefreshSnapshot(
    val settings: TranslationEngineSettings,
    val model: OfflineModel,
    val modelState: OfflineModelState,
    val installedVersion: String?,
)

/** Applies a snapshot without overwriting a download or a delete that is in flight. */
private fun TranslationUiState.refreshed(
    snapshot: RefreshSnapshot,
    working: Boolean,
    providerConfigured: Boolean,
): TranslationUiState = copy(
    available = true,
    loaded = true,
    engine = snapshot.settings.engine,
    model = snapshot.model,
    modelState = if (working) modelState else snapshot.modelState,
    installedVersion = if (working) installedVersion else snapshot.installedVersion,
    progress = if (working) progress else null,
    providerConfigured = providerConfigured,
)

/** Maps a downloader's progress to the card's state: the file arrives, then it is checked. */
private fun TranslationUiState.report(progress: OfflineDownloadProgress): TranslationUiState = when (progress) {
    is OfflineDownloadProgress.Downloading -> copy(
        modelState = OfflineModelState.Downloading,
        progress = progress,
    )

    OfflineDownloadProgress.Verifying -> copy(
        modelState = OfflineModelState.Checking,
        progress = progress,
    )
}
