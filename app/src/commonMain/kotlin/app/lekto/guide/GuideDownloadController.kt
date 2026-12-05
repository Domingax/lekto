package app.lekto.guide

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.artifact.ArtifactInstallController
import app.lekto.artifact.ArtifactUiState
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.language.LanguageCatalog
import app.lekto.core.language.OfferedArtifact
import app.lekto.core.language.OfferedDictionary
import app.lekto.core.language.OfferedLanguage
import app.lekto.core.text.baseLanguage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Where the first launch's background download stands (issue #277). */
enum class GuideDownloadPhase {

    /** No language has been chosen yet. */
    IDLE,

    /** The reader chose a language; the manifest is being read. */
    PREPARING,

    /** The table and the pack are downloading. */
    DOWNLOADING,

    /** Both artefacts are installed. */
    INSTALLED,

    /** The reader stopped the download. */
    STOPPED,

    /** No manifest could be fetched: the transport or the network failed, so a retry is honest. */
    UNAVAILABLE,

    /** The published manifest was fetched but this build does not understand its format. No retry. */
    REFUSED,

    /** The manifest is readable but publishes no data for the chosen language. No retry. */
    LANGUAGE_NOT_OFFERED,

    /** An artefact's download failed. */
    FAILED,
}

/**
 * What the guide says about the background download (issue #277): the phase, the
 * language, the artefacts it covers and their published size, so the line can
 * name the cost before the bytes arrive.
 */
data class GuideDownloadUiState(
    val phase: GuideDownloadPhase = GuideDownloadPhase.IDLE,
    val language: String? = null,
    val artifacts: List<OfferedArtifact> = emptyList(),
) {

    /** The combined published size of the artefacts, or `null` when the manifest names none. */
    val sizeBytes: Long?
        get() = artifacts.mapNotNull(OfferedArtifact::sizeBytes).takeIf { sizes -> sizes.isNotEmpty() }?.sum()

    /** Whether a download is in flight or on its way. */
    val isRunning: Boolean
        get() = phase == GuideDownloadPhase.PREPARING || phase == GuideDownloadPhase.DOWNLOADING
}

/**
 * The first launch's background download (issue #277): after the language answer
 * it reads the **Language manifest** — only then, so the language list itself
 * never waits on a fetch — and starts the chosen language's **Difficulty table**
 * and **Dictionary pack** through the same install controller the **Languages**
 * surface uses, announcing their combined size and letting the reader stop them.
 *
 * The demonstration never gates on it: every guide screen reads the sample's own
 * colour maps and glossary, so it works before, during and after the download. A
 * manifest that cannot be fetched leaves [GuideDownloadPhase.UNAVAILABLE]; one this
 * build refuses leaves [GuideDownloadPhase.REFUSED]; one that does not publish the
 * chosen language leaves [GuideDownloadPhase.LANGUAGE_NOT_OFFERED] rather than
 * failing the guide, and the line names which of the three it is.
 *
 * The pack it chooses is the reader's own **Translation language** when the
 * manifest publishes one, otherwise the first published pack: the guide lists
 * languages, not pairs, and a first launch still wants its lookup answered.
 *
 * Both artefacts' verdicts are read from the one shared state map (issue #386),
 * so the guide and the **Languages** surface can never disagree about what is
 * installed.
 */
@Suppress("LongParameterList") // The catalogue, the install controller, the choice and the scope.
class GuideDownloadController(
    private val catalog: LanguageCatalog?,
    private val artifacts: ArtifactInstallController?,
    private val translationLanguage: () -> String?,
    private val onOffered: (List<OfferedLanguage>) -> Unit = {},
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
) {

    /** The current phase and what it covers, observed by the guide's language question. */
    var state by mutableStateOf(GuideDownloadUiState())
        private set

    private var preparation: Job? = null
    private var watching: Job? = null
    private var target: OfferedLanguage? = null

    /**
     * Starts [language]'s download: the manifest is read (or refetched) off the
     * UI thread, the published table and pack are handed to the shared install
     * controller, and the phase follows them. A download already running for the
     * same language, or already installed for it, is left alone; choosing another
     * language retargets the transfer rather than stacking a second one.
     */
    fun start(language: String) {
        if (state.isRunning && sameLanguage(language)) return
        if (state.phase == GuideDownloadPhase.INSTALLED && sameLanguage(language)) return
        cancelWork()
        state = GuideDownloadUiState(GuideDownloadPhase.PREPARING, language)
        // The preparation blocks on the manifest fetch, so it must land on the
        // injected dispatcher, never the composition's (UI) thread: Android forbids
        // network there (the desktop JVM only tolerates it). The scope keeps the
        // launch tied to the guide's lifetime, so dispose still cancels it.
        preparation = scope.launch(dispatcher) { prepare(language) }
    }

    /**
     * Re-runs the preparation after a failure or an unreachable manifest: the
     * reader's `Retry`, which reads the manifest again and starts the installs
     * afresh rather than giving up silently. A refused handshake or a language the
     * manifest does not publish has no retry: nothing the reader can do would change
     * the answer, so the line offers none.
     */
    fun retry() {
        if (state.isRunning) return
        if (state.phase !in RETRYABLE_PHASES) return
        state.language?.let(::start)
    }

    /** Resumes a download the reader stopped, through the same preparation. */
    fun resume() {
        if (state.phase == GuideDownloadPhase.STOPPED) retry()
    }

    /** Stops the download at once, cancelling the installs and the line's watch. */
    fun stop() {
        if (!state.isRunning) return
        cancelWork()
        state = state.copy(phase = GuideDownloadPhase.STOPPED)
    }

    /** The preparation itself: read the manifest, plan the artefacts, start them and watch. */
    private fun prepare(language: String) {
        val plan = guideDownloadPlan(catalog, language, translationLanguage, onOffered)
        when (plan) {
            is GuideDownloadPlan.Ready -> launch(plan)
            is GuideDownloadPlan.Failed -> state = state.copy(phase = plan.phase)
        }
    }

    /** Starts a planned pair and follows it. */
    private fun launch(plan: GuideDownloadPlan.Ready) {
        target = plan.offered
        state = GuideDownloadUiState(GuideDownloadPhase.DOWNLOADING, plan.offered.language, plan.artifacts)
        startInstalls(plan.offered)
        watch(plan.artifacts)
    }

    /** Cancels the preparation and the watch, and stops whatever the installs are running. */
    private fun cancelWork() {
        val wasRunning = state.isRunning
        preparation?.cancel()
        watching?.cancel()
        target?.let { offered ->
            if (wasRunning) {
                offered.difficulty?.let { artifact -> artifacts?.stop(artifact.name) }
                guideChosenPack(offered, translationLanguage())?.let { chosen ->
                    artifacts?.stop(chosen.artifact.name)
                }
            }
        }
        target = null
    }

    private fun sameLanguage(language: String): Boolean =
        state.language?.let { chosen -> baseLanguage(chosen) == baseLanguage(language) } ?: false

    /** The artefacts the chosen language publishes: its table, and the pack for the reader's translation language. */
    private fun startInstalls(offered: OfferedLanguage) {
        offered.difficulty?.let { artifact -> artifacts?.installDifficulty(offered.language, artifact) }
        guideChosenPack(offered, translationLanguage())?.let { published ->
            artifacts?.installDictionary(offered.language, published.translationLanguage, published.artifact)
        }
    }

    /**
     * Follows the shared state map until every planned artefact is installed or
     * one fails, unless the reader stopped.
     */
    private fun watch(planned: List<OfferedArtifact>) {
        val states = artifacts?.states ?: MutableStateFlow(emptyMap())
        watching = scope.launch {
            val result = states.map { current -> guideVerdict(planned, current) }
                .first { verdict -> verdict != Verdict.WAITING }
            if (state.phase != GuideDownloadPhase.DOWNLOADING) return@launch
            when (result) {
                Verdict.READY -> state = state.copy(phase = GuideDownloadPhase.INSTALLED)
                Verdict.FAILED -> state = state.copy(phase = GuideDownloadPhase.FAILED)
                Verdict.WAITING -> Unit
            }
        }
    }
}

/** The phases a retry can improve: the transport failed, an artefact failed, or the reader stopped. */
private val RETRYABLE_PHASES = setOf(
    GuideDownloadPhase.UNAVAILABLE,
    GuideDownloadPhase.FAILED,
    GuideDownloadPhase.STOPPED,
)

/** The artefacts [offered] publishes: its table, and the pack for the reader's translation language. */
internal fun guidePlanOf(offered: OfferedLanguage, translationLanguage: String?): List<OfferedArtifact> =
    listOfNotNull(offered.difficulty, guideChosenPack(offered, translationLanguage)?.artifact)

/** The reader's own translation language's pack, or the first published one. */
private fun guideChosenPack(offered: OfferedLanguage, translationLanguage: String?): OfferedDictionary? {
    val wanted = translationLanguage?.let(::baseLanguage)
    return offered.dictionaries.firstOrNull { published -> baseLanguage(published.translationLanguage) == wanted }
        ?: offered.dictionaries.firstOrNull()
}

/** The shared map's verdict for the planned artefacts: every one installed, or one failed. */
private fun guideVerdict(planned: List<OfferedArtifact>, states: Map<String, ArtifactUiState>): Verdict {
    val outcomes = planned.mapNotNull { artifact ->
        states[artifact.name]?.let(::guideOutcome)
    }
    return when {
        outcomes.any { outcome -> outcome == Outcome.FAILED } -> Verdict.FAILED
        outcomes.isEmpty() && planned.isEmpty() -> Verdict.READY
        outcomes.isNotEmpty() && outcomes.all { outcome -> outcome == Outcome.DONE } -> Verdict.READY
        else -> Verdict.WAITING
    }
}

/**
 * One planned artefact's state: a download in flight waits, a failure or a refused
 * file loses, an installed one wins.
 */
private fun guideOutcome(state: ArtifactUiState): Outcome = when {
    state.installing -> Outcome.WAITING
    state.error != null -> Outcome.FAILED
    state.status is ArtifactState.Ready -> Outcome.DONE
    state.status is ArtifactState.Corrupt || state.status is ArtifactState.Incompatible -> Outcome.FAILED
    else -> Outcome.WAITING
}

private enum class Outcome { WAITING, DONE, FAILED }

private enum class Verdict { WAITING, READY, FAILED }
