package app.lekto.integrations.anki

import app.lekto.core.vocabulary.VocabularyEntry

/**
 * Whether Lekto may offer to send a word to Anki (issue #344; ticket #433).
 *
 * The product treats everything except [AVAILABLE] the same way: the send
 * affordances are hidden and the Settings row stays visible and says why — on
 * Android in one of the two reasons below, on desktop through the install box
 * the row opens (ADR-0068). The values are named for what the bridge can do, not
 * for what is installed: desktop has no AnkiDroid, so "not installed" would
 * describe the wrong platform. [API_DISABLED] is the one remaining Android-only
 * state, because only AnkiDroid has an API a reader switches off.
 */
enum class AnkiAvailability {
    /** The platform bridge can reach a usable Anki right now. */
    AVAILABLE,

    /** AnkiDroid is installed but its API is disabled, so the provider cannot be resolved. */
    API_DISABLED,

    /**
     * No usable Anki answers: AnkiDroid is absent on Android, Anki or AnkiConnect
     * is not answering on desktop, or the platform wires no driver at all.
     */
    UNAVAILABLE,
}

/**
 * Which cards a send creates (issue #344). The setting is global and applies to
 * new sends only: notes already in Anki are never updated or deleted.
 */
enum class AnkiCards {
    /** A recognition card and a context fill-in-the-blank card, when the note has a context. */
    BOTH,

    /** A recognition card only. */
    RECOGNITION,

    /** A context fill-in-the-blank card only, falling back to recognition without a context. */
    CONTEXT,
}

/**
 * Where a send goes: the **Reading language** whose deck receives the note and
 * the card choice in force when it is sent.
 *
 * [language] is resolved by the app before a send — the entry's own language,
 * or the current reading language for an entry saved before languages were
 * recorded. It is a BCP-47 tag; the deck, the tag and the `Key` all use its base
 * form, so `fr-CA` and `fr` name the same deck and the same note.
 */
data class AnkiTarget(val language: String, val cards: AnkiCards = AnkiCards.BOTH) {

    /** The deck a send creates its note in, e.g. `Lekto::Français`. */
    val deckName: String get() = ankiDeckName(language)
}

/** One word the user asked to send, with the book it was saved from. */
data class AnkiSendRequest(val entry: VocabularyEntry, val bookTitle: String?, val target: AnkiTarget)

/**
 * Why a send did not add a note. These are typed so the app maps each to its own
 * localised line; a driver never leaks a provider or exception message into the
 * UI.
 *
 * [abortsBatch] says whether a bulk send must stop at this failure instead of
 * trying the next word: a denial, an unreachable bridge or an unusable note type
 * is a property of the whole batch, so trying again would only repeat the same
 * line. A per-note [FAILED] leaves the rest of the batch alone.
 */
enum class AnkiFailure(val abortsBatch: Boolean = false) {
    /** The platform bridge could not reach a usable Anki; the send never reached it. */
    UNAVAILABLE(abortsBatch = true),

    /** The provider was reachable but answered that its API is off. */
    BRIDGE_DISABLED(abortsBatch = true),

    /** The `READ_WRITE_DATABASE` permission was denied, so the send was abandoned. */
    PERMISSION_DENIED(abortsBatch = true),

    /** An existing `Lekto` note type has a shape the bridge cannot use. */
    INCOMPATIBLE_NOTE_TYPE(abortsBatch = true),

    /** Any other provider failure. A duplicate the provider rejects is `AlreadyThere`, not a failure. */
    FAILED,
}

/** What one send did. */
sealed interface AnkiSendResult {

    /**
     * The note was added. [recognition] and [context] say which cards the note
     * **has**, whichever of them the setting then suspends — a suspended card
     * still exists. [fallbackToRecognition] is true when the context card was
     * asked for but the note had no context prompt, so only recognition was
     * created. [suspendFailed] is true when the note landed but the unwanted card
     * could not be suspended, so it is still active; the note is still an
     * addition, never a failure. The default keeps platforms without a suspension
     * step unchanged (ticket #434).
     */
    data class Added(
        val recognition: Boolean,
        val context: Boolean,
        val fallbackToRecognition: Boolean,
        val suspendFailed: Boolean = false,
    ) : AnkiSendResult

    /** The target deck already holds a note with this word's `Key`; nothing was added. */
    data object AlreadyThere : AnkiSendResult

    /** The send failed for [reason]; the word stays saved in Lekto. */
    data class Failed(val reason: AnkiFailure) : AnkiSendResult
}

/** One word a batch could not send, named so the result sheet can list it. */
data class AnkiWordFailure(val word: String, val reason: AnkiFailure)

/**
 * What a batch did: how many notes were added and skipped, each per-word failure
 * in order, the words that fell back to recognition because they had no context,
 * and — when the batch could not continue — [aborted].
 *
 * [aborted] is a whole-batch condition ([AnkiFailure.abortsBatch]): the batch
 * stopped at it, so there is no per-word failure to name and the words after it
 * were never attempted. The app reports it as one line instead of repeating the
 * same reason once per selected word.
 *
 * [fallbacks] names the words an [AnkiCards.CONTEXT] setting had to send as
 * recognition because they have no context prompt; they are part of [added], not
 * a failure, and the result sheet states them once.
 *
 * [leftActive] names the words whose note landed but whose unwanted card could
 * not be suspended (ticket #434). They are part of [added], never failures, and
 * the result sheet states the fact once.
 */
data class AnkiBatchResult(
    val added: Int,
    val skipped: Int,
    val failures: List<AnkiWordFailure>,
    val fallbacks: List<String> = emptyList(),
    val leftActive: List<String> = emptyList(),
    val aborted: AnkiFailure? = null,
) {

    /**
     * How many words failed: every named failure, plus the batch's one refusal
     * when it stopped early. The words after an abort were never attempted, so
     * the counts do not add up to the selection — [aborted] says why.
     */
    val failed: Int get() = failures.size + if (aborted == null) 0 else 1
}

/**
 * The outbound Anki port (issue #344; ADR-0054): one-way, optional and explicit.
 *
 * The driver behind it is AnkiDroid's `ContentProvider` on Android and
 * AnkiConnect's local HTTP API on desktop. The port deliberately has no read-back method: Lekto
 * never learns Anki's scheduling, and no Anki id or "sent" flag reaches the
 * Vault. The app composes the bridge; `core` never names Anki.
 */
interface AnkiBridge {

    /**
     * Whether the platform driver can reach a usable Anki right now. This is a
     * platform call and may block — Android resolves a provider, desktop makes up
     * to two HTTP exchanges — so the app reads it off the UI thread (ticket #433).
     */
    fun availability(): AnkiAvailability

    /** Sends one saved word and reports what happened to its note. */
    suspend fun send(request: AnkiSendRequest): AnkiSendResult

    /**
     * Sends [requests] in order and keeps going past a per-word failure, so a
     * partial batch reports every word it could not send instead of aborting the
     * rest. A failure that is a whole-batch condition — a denied permission, an
     * unreachable bridge, an unusable note type — stops the batch and lands in
     * [AnkiBatchResult.aborted], because every later word would report the same
     * line. The default folds [send]; a driver may override it to share setup (a
     * deck lookup, a note-type check) across the whole batch, and reuses
     * [sendEach] so the per-word rules stay in this one place.
     */
    suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult =
        sendEach(requests) { request -> send(request) }
}

/**
 * The batch rules every driver shares: each word's result is counted or named,
 * a per-word failure is kept and stepped over, and a whole-batch condition stops
 * the batch with its one refusal. A driver whose only difference is preparation
 * — the desktop note type and deck ensured once — passes its own per-word
 * [send] and inherits exactly this reporting (ticket #435).
 */
internal suspend fun sendEach(
    requests: List<AnkiSendRequest>,
    send: suspend (AnkiSendRequest) -> AnkiSendResult,
): AnkiBatchResult {
    var added = 0
    var skipped = 0
    val failures = mutableListOf<AnkiWordFailure>()
    val fallbacks = mutableListOf<String>()
    val leftActive = mutableListOf<String>()
    for (request in requests) {
        when (val result = send(request)) {
            is AnkiSendResult.Added -> {
                added++
                result.record(request.entry.surface, fallbacks, leftActive)
            }

            AnkiSendResult.AlreadyThere -> skipped++

            is AnkiSendResult.Failed ->
                if (result.reason.abortsBatch) {
                    return AnkiBatchResult(
                        added = added,
                        skipped = skipped,
                        failures = failures,
                        fallbacks = fallbacks,
                        leftActive = leftActive,
                        aborted = result.reason,
                    )
                } else {
                    failures += AnkiWordFailure(request.entry.surface, result.reason)
                }
        }
    }
    return AnkiBatchResult(
        added = added,
        skipped = skipped,
        failures = failures,
        fallbacks = fallbacks,
        leftActive = leftActive,
    )
}

/** Records the two facts an added note can carry about its word: a fallback and a card left active. */
private fun AnkiSendResult.Added.record(
    surface: String,
    fallbacks: MutableList<String>,
    leftActive: MutableList<String>,
) {
    if (fallbackToRecognition) fallbacks += surface
    if (suspendFailed) leftActive += surface
}
