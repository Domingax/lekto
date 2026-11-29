package app.lekto.anki

import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiSendResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * What the app renders about the Anki bridge (issue #344; ticket #350).
 *
 * [availability] starts [AnkiAvailability.NOT_INSTALLED] and is read once at
 * composition, so a bridge that is never wired and an absent AnkiDroid look the
 * same: every send affordance stays hidden, with no nag and no explanation.
 * [cards] and [decks] are the shape ticket #352's Settings screen extends; until
 * then the card choice is both and the deck map is empty because the deck name
 * is derived from the language at send time.
 */
data class AnkiUiState(
    val availability: AnkiAvailability = AnkiAvailability.NOT_INSTALLED,
    val cards: AnkiCards = AnkiCards.BOTH,
    /** The target deck per reading language, filled by #352's Settings screen. */
    val decks: Map<String, String> = emptyMap(),
) {

    /** Whether a send affordance may appear at all. */
    val available: Boolean get() = availability == AnkiAvailability.AVAILABLE
}

/**
 * The app's Anki state holder (issue #344; ticket #350): it exposes the bridge's
 * availability and forwards sends, off the UI thread because the Android driver
 * makes blocking binder calls.
 *
 * It deliberately does not own a send's inline feedback: that is transient view
 * state, hosted beside the panel that raised it, so a send in the reader never
 * leaks into the Vocabulary list. It also never raises `LocalChanges`: an Anki
 * send is not a **Vault** write (ADR-0053).
 *
 * The [dispatcher] is injected because the driver blocks, and a hard-coded one
 * cannot be driven by virtual time (docs/development.md, "Deterministic seams").
 */
class AnkiController(
    private val bridge: AnkiBridge,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    private val _state = MutableStateFlow(AnkiUiState())
    val state: StateFlow<AnkiUiState> = _state.asStateFlow()

    /**
     * Reads whether the bridge can reach Anki and publishes it. The check is a
     * cheap platform read, but it is still a platform call, so it runs on
     * [dispatcher] rather than the composition thread.
     */
    suspend fun refreshAvailability() {
        val availability = withContext(dispatcher) { bridge.availability() }
        _state.update { current -> current.copy(availability = availability) }
    }

    /** Sends one saved word and reports what happened to its note. */
    suspend fun send(request: AnkiSendRequest): AnkiSendResult = withContext(dispatcher) { bridge.send(request) }

    /** Sends [requests] in order, keeping a partial batch's failures (ticket #351). */
    suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult =
        withContext(dispatcher) { bridge.sendAll(requests) }
}
