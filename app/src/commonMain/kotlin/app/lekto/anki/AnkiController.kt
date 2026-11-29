package app.lekto.anki

import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiCards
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
 * What the app renders about the Anki bridge (issue #344; tickets #350, #352).
 *
 * [availability] starts [AnkiAvailability.NOT_INSTALLED] and is read once at
 * composition, so a bridge that is never wired and an absent AnkiDroid look the
 * same: every send affordance stays hidden, with no nag and no explanation, and
 * the Settings row is visible but inert.
 * [cards] is the device's card choice, loaded from the app-private store and
 * applied to new sends only. [decks] maps each **Reading language** to the deck a
 * send creates there; the app fills it from the reader's languages, so it never
 * enters the **Vault**.
 */
data class AnkiUiState(
    val availability: AnkiAvailability = AnkiAvailability.NOT_INSTALLED,
    val cards: AnkiCards = AnkiCards.BOTH,
    /** The target deck per reading language, filled by the composition root. */
    val decks: Map<String, String> = emptyMap(),
) {

    /** Whether a send affordance may appear at all. */
    val available: Boolean get() = availability == AnkiAvailability.AVAILABLE
}

/**
 * The app's Anki state holder (issue #344; tickets #350, #352): it exposes the
 * bridge's availability, holds the card choice and forwards sends, off the UI
 * thread because the Android driver makes blocking binder calls.
 *
 * It deliberately does not own a send's inline feedback: that is transient view
 * state, hosted beside the panel that raised it, so a send in the reader never
 * leaks into the Vocabulary list. It also never raises `LocalChanges`: an Anki
 * send is not a **Vault** write (ADR-0053).
 *
 * [settings] is the app-private store the choice is read from and written to; it
 * is optional so a build or a test without one still holds the choice in memory.
 * Loading and saving are small file reads in the same synchronous style as the
 * other device-local settings controllers.
 *
 * The [dispatcher] is injected because the driver blocks, and a hard-coded one
 * cannot be driven by virtual time (docs/development.md, "Deterministic seams").
 */
class AnkiController(
    private val bridge: AnkiBridge,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val settings: AnkiSettingsStore? = null,
) {

    private val _state = MutableStateFlow(AnkiUiState(cards = settings?.load()?.cards ?: AnkiCards.BOTH))
    val state: StateFlow<AnkiUiState> = _state.asStateFlow()

    /** The card choice in force for a new send, so a send never uses a stale one. */
    val cards: AnkiCards get() = _state.value.cards

    /**
     * Reads whether the bridge can reach Anki and publishes it. The check is a
     * cheap platform read, but it is still a platform call, so it runs on
     * [dispatcher] rather than the composition thread.
     */
    suspend fun refreshAvailability() {
        val availability = withContext(dispatcher) { bridge.availability() }
        _state.update { current -> current.copy(availability = availability) }
    }

    /**
     * Makes [cards] the choice for every following send (ticket #352). It applies
     * at once — the choice is reversible, so it needs no confirmation — and is
     * written to the store before the state moves. Notes already in Anki are
     * untouched: the choice is read when a send is built, never applied to one
     * that landed.
     */
    fun chooseCards(cards: AnkiCards) {
        settings?.save(AnkiSettings(cards))
        _state.update { current -> current.copy(cards = cards) }
    }

    /** Sends one saved word and reports what happened to its note. */
    suspend fun send(request: AnkiSendRequest): AnkiSendResult = withContext(dispatcher) { bridge.send(request) }

    /** Sends [requests] in order, keeping a partial batch's failures (ticket #351). */
    suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult =
        withContext(dispatcher) { bridge.sendAll(requests) }
}
