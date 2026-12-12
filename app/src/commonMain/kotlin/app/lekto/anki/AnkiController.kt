package app.lekto.anki

import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.AnkiSettings
import app.lekto.integrations.anki.AnkiSettingsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * How a platform treats a probe that falls below the session's availability
 * (ticket #433; ADR-0068). The composition root supplies the rule, because the
 * answer depends on what Anki is on that platform.
 */
enum class AnkiAvailabilityPolicy {

    /**
     * A probe may only raise the session: once Anki has answered, closing it
     * changes nothing because the next probe could catch it reopening. A send
     * that meets an unreachable bridge is a fact the reader acted on, so it may
     * lower the session and take the action back (ticket #438; ADR-0068).
     * Desktop uses this because Anki is an application the reader closes and
     * reopens while reading.
     */
    STICKY,

    /**
     * Every probe replaces the last, so an Anki that disappears takes its send
     * affordances with it. Android uses this because AnkiDroid can be removed or
     * its API switched off while the app is in the foreground (issue #353).
     */
    REPLACING,
}

/**
 * What the app renders about the Anki bridge (issue #344; tickets #350, #352).
 *
 * [availability] starts [AnkiAvailability.UNAVAILABLE] and is read off the UI
 * thread, so a bridge that is never wired and an absent Anki look the same: every
 * send affordance stays hidden. The Settings row stays visible on both platforms
 * and states why; on desktop it still opens the screen that explains what to
 * install. The platform's [AnkiAvailabilityPolicy] decides whether a later probe
 * can lower that state, so desktop keeps its actions once Anki has answered
 * (ticket #433) while Android follows AnkiDroid as it is removed or disabled
 * (issue #353). A send that meets an unreachable bridge lowers [availability] on
 * either policy: an action the reader already took is the strongest evidence
 * Anki is gone (ticket #438).
 * [cards] is the device's card choice, loaded from the app-private store and
 * applied to new sends only. [cardsLoaded] says whether that read has landed: a
 * slow disk must not flash the wrong choice, so the surfaces show nothing until
 * the choice is known rather than the default followed by the stored one.
 * [decks] maps each **Reading language** to the deck a send creates there; the app
 * fills it from the reader's languages, so it never enters the **Vault**.
 */
data class AnkiUiState(
    val availability: AnkiAvailability = AnkiAvailability.UNAVAILABLE,
    val cards: AnkiCards = AnkiCards.BOTH,
    /** Whether [cards] was read from the store; false until the read lands. */
    val cardsLoaded: Boolean = false,
    /** The target deck per reading language, filled by the composition root. */
    val decks: Map<String, String> = emptyMap(),
) {

    /** Whether a send affordance may appear at all. */
    val available: Boolean get() = availability == AnkiAvailability.AVAILABLE
}

/**
 * The app's Anki state holder (issue #344; tickets #350, #352): it exposes the
 * bridge's availability, holds the card choice and forwards sends, off the UI
 * thread because both drivers block — a binder call on Android, up to two HTTP
 * exchanges on desktop.
 *
 * It deliberately does not own a send's inline feedback: that is transient view
 * state, hosted beside the panel that raised it, so a send in the reader never
 * leaks into the Vocabulary list. It also never raises `LocalChanges`: an Anki
 * send is not a **Vault** write (ADR-0054).
 *
 * [settings] is the app-private store the choice is read from and written to; it
 * is optional so a build or a test without one still holds the choice in memory.
 * The store is read by [loadSettings], not by the constructor, so a slow disk
 * never holds up composition (ticket #353). A read the disk refuses leaves the
 * current choice — and [AnkiUiState.cardsLoaded] — alone, and a write it refuses
 * keeps the previous choice rather than claiming one the device did not store.
 *
 * [policy] is the platform's availability rule: desktop keeps a probe that has
 * risen, Android lets every probe replace the last. It is supplied by the
 * composition root rather than guessed here, because only the platform knows
 * whether Anki is an application the reader closes (ADR-0068).
 *
 * The [dispatcher] is injected because the driver blocks, and a hard-coded one
 * cannot be driven by virtual time (docs/development.md, "Deterministic seams").
 */
class AnkiController(
    private val bridge: AnkiBridge,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val settings: AnkiSettingsStore? = null,
    private val policy: AnkiAvailabilityPolicy = AnkiAvailabilityPolicy.REPLACING,
) {

    private val _state = MutableStateFlow(AnkiUiState())
    val state: StateFlow<AnkiUiState> = _state.asStateFlow()

    /** The card choice in force for a new send, so a send never uses a stale one. */
    val cards: AnkiCards get() = _state.value.cards

    /**
     * Reads whether the bridge can reach Anki and publishes it. The probe is a
     * platform call — up to two blocking HTTP exchanges on desktop — so it runs
     * on [dispatcher] rather than the composition thread. The app reads it again
     * whenever it returns to the foreground — AnkiDroid's API can be enabled
     * mid-session and Anki can be opened while the reader reads.
     *
     * [policy] decides what a falling probe does: [AnkiAvailabilityPolicy.STICKY]
     * keeps the session's high-water mark (a failed probe changes nothing, and a
     * send reports the failure it met), while
     * [AnkiAvailabilityPolicy.REPLACING] takes the probe as it is, so a vanished
     * AnkiDroid hides the affordances it used to offer. Under the sticky rule
     * [AnkiAvailability.API_DISABLED] sits above [AnkiAvailability.UNAVAILABLE]
     * because it names the same absence more precisely.
     */
    suspend fun refreshAvailability() {
        val probed = withContext(dispatcher) { bridge.availability() }
        _state.update { current ->
            val availability = if (policy == AnkiAvailabilityPolicy.STICKY &&
                probed.rank <= current.availability.rank
            ) {
                current.availability
            } else {
                probed
            }
            current.copy(availability = availability)
        }
    }

    /**
     * Reads the card choice off the composition thread. A store that is absent
     * leaves the in-memory default as the truth. A read that throws keeps the last
     * good choice — or the default before any read — and still marks the choice as
     * read, so the Settings row never sticks on an unknown (ticket #353).
     */
    suspend fun loadSettings() {
        val store = settings ?: run {
            _state.update { current -> current.copy(cardsLoaded = true) }
            return
        }
        val loaded = withContext(dispatcher) { runCatching { store.load() }.getOrNull() }
        _state.update { current -> current.copy(cards = loaded?.cards ?: current.cards, cardsLoaded = true) }
    }

    /**
     * Makes [cards] the choice for every following send (ticket #352). It applies
     * at once — the choice is reversible, so it needs no confirmation — once the
     * store has taken it. The write is a blocking disk call, so it runs on
     * [dispatcher]; a write the disk refuses keeps the previous choice, because
     * the reader would otherwise see a setting that would not survive a relaunch
     * (ticket #353). Notes already in Anki are untouched: the choice is read when
     * a send is built, never applied to one that landed.
     */
    suspend fun chooseCards(cards: AnkiCards) {
        val store = settings
        val saved = store == null ||
            withContext(dispatcher) { runCatching { store.save(AnkiSettings(cards)) }.getOrDefault(false) }
        if (!saved) return
        _state.update { current -> current.copy(cards = cards, cardsLoaded = true) }
    }

    /** Sends one saved word and reports what happened to its note. */
    suspend fun send(request: AnkiSendRequest): AnkiSendResult {
        val result = withContext(dispatcher) { bridge.send(request) }
        if (result is AnkiSendResult.Failed && result.reason == AnkiFailure.UNAVAILABLE) demote()
        return result
    }

    /** Sends [requests] in order, keeping a partial batch's failures (ticket #351). */
    suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult {
        val batch = withContext(dispatcher) { bridge.sendAll(requests) }
        if (batch.aborted == AnkiFailure.UNAVAILABLE) demote()
        return batch
    }

    /**
     * Takes the send affordances back after a send met no reachable bridge. It
     * runs on the caller's dispatcher because it only updates the state flow; the
     * send itself already ran off the UI thread. A state that is already below
     * [AnkiAvailability.AVAILABLE] is left alone, so a more precise Android reason
     * is never replaced by the generic one.
     */
    private fun demote() {
        _state.update { current ->
            if (current.availability == AnkiAvailability.AVAILABLE) {
                current.copy(availability = AnkiAvailability.UNAVAILABLE)
            } else {
                current
            }
        }
    }
}

/**
 * How far each value has risen, so a sticky probe can only move the session up.
 * "No usable Anki" is the floor, an Android API switched off names the same
 * absence more precisely, and a reachable bridge is the top. The replacing rule
 * never reads this.
 */
private val AnkiAvailability.rank: Int
    get() = when (this) {
        AnkiAvailability.UNAVAILABLE -> 0
        AnkiAvailability.API_DISABLED -> 1
        AnkiAvailability.AVAILABLE -> 2
    }
