package app.lekto.artifact

import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.language.OfferedArtifact
import app.lekto.core.language.OfferedLanguage
import app.lekto.dictionary.DictionaryServices
import app.lekto.difficulty.DifficultyServices
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the **Languages** surface shows about one published artifact (issues #148, #149). */
data class ArtifactUiState(
    val status: ArtifactState = ArtifactState.NotInstalled,
    val installing: Boolean = false,
    val error: AppMessage? = null,
)

/**
 * The state holder every artifact in the **Language manifest** shares (issue
 * #386): it reports what is installed for each published **Difficulty table** and
 * **Dictionary pack**, runs the on-demand download off the UI thread, and keeps
 * one map keyed by the manifest's [OfferedArtifact.name].
 *
 * One map and one body replace the two controllers that had drifted, so the
 * **Languages** surface and the first-launch **Guide** read the same facts. The
 * [dispatcher] is injected because a hard-coded one cannot be driven by virtual
 * time (docs/development.md, "Deterministic seams").
 *
 * [onInstalled] runs after any successful install. The difficulty table and the
 * dictionary pack both change what the reader can see, so the composition wires
 * it to the mastery composition's one invalidation (ADR-0030).
 */
@Suppress("LongParameterList") // The two services, the dispatcher, the scope and the one callback are independent.
class ArtifactInstallController(
    private val difficulty: DifficultyServices? = null,
    private val dictionary: DictionaryServices? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
    private val onInstalled: () -> Unit = {},
) {

    private val _states = MutableStateFlow<Map<String, ArtifactUiState>>(emptyMap())

    /** The download each published artifact currently has in flight, so a stop can cancel it. */
    private val downloads = mutableMapOf<String, Job>()

    /** Each published artifact's state, keyed by its manifest artifact name. */
    val states: StateFlow<Map<String, ArtifactUiState>> = _states.asStateFlow()

    /**
     * Reads each published artifact's installed state, so the surface reports
     * what is already there. It inspects the derived store (a cheap, blocking
     * read, as each artifact's status always was), so it runs where the surface
     * composes rather than per frame; an artifact already downloading keeps its
     * progress and error.
     */
    fun refresh(languages: List<OfferedLanguage>) {
        val current = _states.value
        val inspected = current.toMutableMap()
        languages.forEach { offered ->
            offered.difficulty?.let { artifact ->
                inspected[artifact.name] = current.stateOf(artifact.name).copy(
                    status = difficulty?.installer(offered.language)?.status() ?: ArtifactState.NotInstalled,
                )
            }
            offered.dictionaries.forEach { published ->
                inspected[published.artifact.name] = current.stateOf(published.artifact.name).copy(
                    status = dictionary
                        ?.installer(offered.language, published.translationLanguage)
                        ?.status() ?: ArtifactState.NotInstalled,
                )
            }
        }
        _states.value = inspected
    }

    /**
     * Downloads and installs [language]'s **Difficulty table** from [artifact] the
     * manifest published, following its own URL and checking its digest, and
     * reporting progress and catching failure so the surface stays usable
     * (issues #148, #305).
     */
    fun installDifficulty(language: String, artifact: OfferedArtifact) {
        val installer = difficulty?.installer(language) ?: return
        install(artifact, TextKey.MESSAGE_DIFFICULTY_DOWNLOAD_FAILED) { installer }
    }

    /**
     * Downloads and installs the **Dictionary pack** [artifact] the manifest
     * published for [readingLanguage] × [translationLanguage], following its own
     * URL and checking its digest (issues #149, #305).
     */
    fun installDictionary(readingLanguage: String, translationLanguage: String, artifact: OfferedArtifact) {
        val installer = dictionary?.installer(readingLanguage, translationLanguage) ?: return
        install(artifact, TextKey.MESSAGE_DICTIONARY_DOWNLOAD_FAILED) { installer }
    }

    /**
     * Stops [artifact]'s download in flight, if any, and clears its installing
     * flag at once (issue #277's `Stop`). A download already past the point of no
     * return may still finish writing its bytes, but the cancelled coroutine never
     * lands its result, so the surface neither reports an artifact the reader
     * stopped nor claims one is still coming.
     */
    fun stop(artifact: String) {
        downloads.remove(artifact)?.cancel()
        update(artifact) { current -> current.copy(installing = false, error = null) }
    }

    /** Dismisses [artifact]'s current error, so the app stays usable after a failure. */
    fun dismissError(artifact: String) {
        update(artifact) { current -> current.copy(error = null) }
    }

    @Suppress("TooGenericExceptionCaught") // A failed download becomes a message; the app stays usable.
    private fun install(
        artifact: OfferedArtifact,
        failureKey: TextKey,
        installer: () -> ArtifactInstaller<*>,
    ) {
        if (stateOf(artifact.name).installing) return
        // Resolve the installer on this thread, so its cache is only ever written
        // from the surface's own thread (docs/development.md, "Deterministic seams").
        val resolved = installer()
        update(artifact.name) { current -> current.copy(installing = true, error = null) }
        downloads[artifact.name] = scope.launch {
            try {
                val status = withContext(dispatcher) { resolved.install(artifact) }
                update(artifact.name) { current -> current.copy(status = status, installing = false) }
                if (status is ArtifactState.Ready) onInstalled()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                update(artifact.name) { current ->
                    current.copy(
                        installing = false,
                        error = AppMessage.failure(failure, failureKey),
                    )
                }
            }
        }
    }

    private fun stateOf(artifact: String): ArtifactUiState = _states.value[artifact] ?: ArtifactUiState()

    private fun update(artifact: String, transform: (ArtifactUiState) -> ArtifactUiState) {
        _states.update { current -> current + (artifact to transform(current.stateOf(artifact))) }
    }

    private fun Map<String, ArtifactUiState>.stateOf(artifact: String): ArtifactUiState =
        this[artifact] ?: ArtifactUiState()
}
