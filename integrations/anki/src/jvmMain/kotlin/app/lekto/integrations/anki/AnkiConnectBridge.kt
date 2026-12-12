package app.lekto.integrations.anki

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * The desktop driver behind [AnkiBridge] (ticket #432, ADR-0068): AnkiConnect's
 * legacy action protocol on the fixed loopback listener, in the order the spike
 * proved — ensure the per-language deck, ensure the global note type, skip an
 * exact `Key` duplicate, add one note, then suspend the card the setting did not
 * ask for — reporting a card that stayed active without calling the note failed.
 *
 * There is no availability cache here: the port only asks whether Anki can be
 * reached right now, and the session's sticky availability belongs to the app
 * (ticket #433). A send therefore always tries, and reports the failure it met.
 *
 * A batch shares that preparation across the selection (ticket #435): the note
 * type is checked once and each deck ensured once, then each word still gets its
 * own note and its own outcome.
 *
 * [transport] is internal so this module's tests can script AnkiConnect without a
 * socket; the public constructor uses the JDK transport on the real endpoint.
 */
class AnkiConnectBridge internal constructor(
    private val transport: AnkiConnectTransport,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AnkiBridge {

    /** The production driver: `java.net.http` to `127.0.0.1:8765`. */
    constructor() : this(JvmAnkiConnectTransport())

    /** The get-or-create steps a send performs before it writes the note. */
    private val preparation = AnkiPreparation(::call)

    /**
     * The smallest pair of calls that proves a usable Anki: `version` proves the
     * add-on answers and `deckNames` proves a collection is open. Any failure —
     * no listener, a timeout, an error payload — is the same closed door to the
     * reader (ticket #432; ADR-0068).
     */
    override fun availability(): AnkiAvailability {
        val version = transport.execute(
            AnkiConnectRequest(ACTION_VERSION, timeout = ANKI_CONNECT_PROBE_TIMEOUT),
        )
        if (version !is AnkiConnectReply.Success) return AnkiAvailability.UNAVAILABLE
        val decks = transport.execute(
            AnkiConnectRequest(ACTION_DECK_NAMES, timeout = ANKI_CONNECT_PROBE_TIMEOUT),
        )
        return if (decks is AnkiConnectReply.Success) AnkiAvailability.AVAILABLE else AnkiAvailability.UNAVAILABLE
    }

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult = withContext(ioDispatcher) {
        attempt {
            val mapping = noteFor(request.entry, request.bookTitle, request.target)
            // The type first: an incompatible type must not leave an empty deck
            // behind, the same order a batch uses (ticket #438).
            preparation.noteType()
            val deckName = preparation.deckName(request.target)
            sendPrepared(mapping, deckName)
        }
    }

    /**
     * A batch prepares what every word needs once (ticket #435): the note type is
     * checked before anything is written, and each distinct target deck is
     * ensured the first time it is needed. Only then does every word get its own
     * note, in the selection's order. One `addNote` per word is deliberate —
     * `addNotes` is an atomic batch, which would lose the port's per-word
     * failures (ADR-0068).
     *
     * The requests stay sequential: AnkiConnect serialises native work, so a
     * second connection would only queue behind the first. An unreachable bridge
     * or an unusable note type aborts the whole batch, because no later word can
     * change it. A deck that cannot be prepared is local to the words targeting
     * it: those words are reported `FAILED` and the other decks keep sending
     * (ticket #438).
     */
    override suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult = withContext(ioDispatcher) {
        if (requests.isEmpty()) return@withContext AnkiBatchResult(added = 0, skipped = 0, failures = emptyList())
        val decks = try {
            preparedDecks(requests.map(AnkiSendRequest::target))
        } catch (failure: AnkiStepFailure) {
            return@withContext AnkiBatchResult(
                added = 0,
                skipped = 0,
                failures = emptyList(),
                aborted = failure.reason,
            )
        }
        sendEach(requests) { request ->
            val deckName = decks[request.target.deckName]
            if (deckName == null) {
                AnkiSendResult.Failed(AnkiFailure.FAILED)
            } else {
                attempt {
                    sendPrepared(
                        mapping = noteFor(request.entry, request.bookTitle, request.target),
                        deckName = deckName,
                    )
                }
            }
        }
    }

    /**
     * The batch's shared preparation: the note type once, then each distinct deck.
     * A note type that fails or has the wrong shape is the whole batch's refusal;
     * a deck that fails for its own reason is left out of the map, so only the
     * words targeting it are refused.
     */
    private fun preparedDecks(targets: List<AnkiTarget>): Map<String, String> {
        preparation.noteType()
        val names = mutableMapOf<String, String>()
        targets.distinctBy(AnkiTarget::deckName).forEach { target ->
            try {
                names[target.deckName] = preparation.deckName(target)
            } catch (failure: AnkiStepFailure) {
                if (failure.reason.abortsBatch) throw failure
            }
        }
        return names
    }

    /** The duplicate check and the add, once the deck and note type are known to be usable. */
    private fun sendPrepared(mapping: AnkiNoteMapping, deckName: String): AnkiSendResult {
        if (isDuplicate(mapping.note, deckName)) return AnkiSendResult.AlreadyThere
        val noteId = addNote(deckName, mapping)
        return AnkiSendResult.Added(
            recognition = true,
            // Suspension changes which card is active, not which cards the note
            // has: an empty context prompt is the only reason there is no ord-1.
            context = mapping.note.hasContextCard,
            fallbackToRecognition = mapping.fallbackToRecognition,
            suspendFailed = suspendUnwantedCard(noteId, mapping),
        )
    }

    /**
     * The duplicate rule ADR-0068 keeps from Android: `findNotes` with the target
     * deck and the note's `Key`, then `notesInfo` and an exact compare. The
     * search may over-match (wildcards, older case folding), so the read-back is
     * what decides; native duplicate detection is disabled on the add because it
     * compares `Word`, not `Key`.
     */
    private fun isDuplicate(note: AnkiNote, deckName: String): Boolean {
        val query = duplicateQuery(deckName, note.key)
        val ids = call(ACTION_FIND_NOTES, buildJsonObject { put("query", query) }) as? JsonArray
            ?: throw AnkiStepFailure(AnkiFailure.FAILED)
        if (ids.isEmpty()) return false
        val notes = call(ACTION_NOTES_INFO, buildJsonObject { put("notes", JsonArray(ids.toList())) }) as? JsonArray
            ?: throw AnkiStepFailure(AnkiFailure.FAILED)
        return notes.any { candidate ->
            val fields = (candidate as? JsonObject)?.get("fields") as? JsonObject
            val storedKey = (fields?.get(KEY_FIELD) as? JsonObject)?.get("value").stringOrNull()
            storedKey == note.key
        }
    }

    /** One note, in one request; `addNotes` is atomic on current AnkiConnect. */
    private fun addNote(deckName: String, mapping: AnkiNoteMapping): Long {
        val note = mapping.note
        val fields = buildJsonObject {
            LektoNoteType.FIELD_NAMES.forEachIndexed { index, name -> put(name, note.fields[index]) }
        }
        val noteObject = buildJsonObject {
            put("deckName", deckName)
            put("modelName", LektoNoteType.NAME)
            put("fields", fields)
            putJsonArray("tags") { note.tags.forEach { tag -> add(JsonPrimitive(tag)) } }
            putJsonObject("options") { put("allowDuplicate", true) }
        }
        return call(ACTION_ADD_NOTE, buildJsonObject { put("note", noteObject) }).longOrNull()
            ?: throw AnkiStepFailure(AnkiFailure.FAILED)
    }

    /**
     * Keeps only the cards the setting asked for by suspending the other one, and
     * returns true when that card is still active. The card is found through
     * `findCards`/`cardsInfo` rather than assumed from the note id, and ord 1 is
     * never touched when the note has no context prompt. The note has already
     * landed, so a refusal or an unreadable reply is one fact to the reader: the
     * note was added and the unwanted card was left active, never that the send
     * failed (ticket #434).
     */
    private fun suspendUnwantedCard(noteId: Long, mapping: AnkiNoteMapping): Boolean {
        val unwantedOrdinal = unwantedOrdinal(mapping) ?: return false
        return try {
            val cardId = noteCards(noteId)
                ?.filterIsInstance<JsonObject>()
                ?.firstOrNull { card -> card["ord"].intOrNull() == unwantedOrdinal }
                ?.get("cardId")
                ?.longOrNull()
            if (cardId == null) {
                true
            } else {
                suspendCard(cardId)
                false
            }
        } catch (_: AnkiStepFailure) {
            true
        }
    }

    private fun suspendCard(cardId: Long) {
        call(
            ACTION_SUSPEND,
            buildJsonObject {
                putJsonArray("cards") { add(JsonPrimitive(cardId)) }
                put("suspend", true)
            },
        )
    }

    /** The cards one note actually has, or `null` when Anki answers with nothing usable. */
    private fun noteCards(noteId: Long): JsonArray? {
        val cardIds = call(
            ACTION_FIND_CARDS,
            buildJsonObject { put("query", "nid:$noteId") },
        ) as? JsonArray
        return if (cardIds.isNullOrEmpty()) {
            null
        } else {
            call(
                ACTION_CARDS_INFO,
                buildJsonObject { put("cards", JsonArray(cardIds.toList())) },
            ) as? JsonArray
        }
    }

    private fun call(action: String, params: JsonObject): JsonElement =
        when (val reply = transport.execute(AnkiConnectRequest(action, params))) {
            is AnkiConnectReply.Success -> reply.value
            is AnkiConnectReply.Failure -> throw AnkiStepFailure(reply.reason.toAnkiFailure())
        }
}

/** The port's one-word result, with a step failure turned into its typed reason. */
private inline fun attempt(block: () -> AnkiSendResult): AnkiSendResult = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (failure: AnkiStepFailure) {
    AnkiSendResult.Failed(failure.reason)
}

/**
 * The get-or-create steps a send must not repeat per word (ticket #435): the
 * per-language deck and the global note type. A single send runs them for its one
 * target; a batch runs the note type once and each distinct deck once, so a large
 * selection is not slow for no reason.
 *
 * [call] is the bridge's guarded transport exchange; every step may throw
 * [AnkiStepFailure], which the caller turns into the batch's refusal.
 */
private class AnkiPreparation(private val call: (String, JsonObject) -> JsonElement) {

    /**
     * The target deck, created on first use. `createDeck` is Anki's get-or-create
     * and is idempotent, so it is safe when the deck already exists; the returned
     * id is then resolved to the name Anki actually stored, because a new child
     * adopts its existing parent's casing (`Lekto::Français` may be stored as
     * `lekto::Français`, spike §4).
     */
    fun deckName(target: AnkiTarget): String {
        val deckId = call(ACTION_CREATE_DECK, buildJsonObject { put("deck", target.deckName) }).longOrNull()
            ?: throw AnkiStepFailure(AnkiFailure.FAILED)
        return call(ACTION_DECK_NAME_FROM_ID, buildJsonObject { put("deckId", deckId) }).stringOrNull()
            ?: throw AnkiStepFailure(AnkiFailure.FAILED)
    }

    /**
     * The global note type: created only when absent, reused when its full shape
     * matches, and refused with [AnkiFailure.INCOMPATIBLE_NOTE_TYPE] when it does
     * not. Existence is the cheap `modelNames` list, never `findModelsByName`:
     * asking for a model Anki does not have is an error envelope, and only the
     * outbound name list answers "absent" without a message to interpret
     * (ADR-0065). `createModel` is never used to repair an existing type.
     */
    fun noteType() {
        if (LektoNoteType.NAME in modelNames()) {
            verifyModel()
        } else {
            call(ACTION_CREATE_MODEL, LektoModelShape.createParams())
        }
    }

    /** Every note type's name, the one existence probe that cannot answer with an error. */
    private fun modelNames(): List<String> {
        val names = call(ACTION_MODEL_NAMES, buildJsonObject { }) as? JsonArray
            ?: throw AnkiStepFailure(AnkiFailure.FAILED)
        return names.mapNotNull { name -> name.stringOrNull() }
    }

    /** An existing type is usable only at its exact shape; a mismatch is never repaired. */
    private fun verifyModel() {
        val found = call(
            ACTION_FIND_MODELS,
            buildJsonObject {
                putJsonArray("modelNames") { add(JsonPrimitive(LektoNoteType.NAME)) }
            },
        )
        val existing = (found as? JsonArray)
            ?.firstOrNull { it is JsonObject } as? JsonObject
            ?: throw AnkiStepFailure(AnkiFailure.INCOMPATIBLE_NOTE_TYPE)
        if (!LektoModelShape.matches(existing)) throw AnkiStepFailure(AnkiFailure.INCOMPATIBLE_NOTE_TYPE)
    }
}

/** A step the send cannot continue past; [reason] is already port vocabulary. */
private class AnkiStepFailure(val reason: AnkiFailure) : Exception()

/** The ordinal the setting leaves suspended, or `null` when both cards stay active. */
private fun unwantedOrdinal(mapping: AnkiNoteMapping): Int? {
    if (!mapping.note.hasContextCard) return null
    return when (mapping.cards) {
        AnkiCards.BOTH -> null
        AnkiCards.RECOGNITION -> CONTEXT_ORDINAL
        AnkiCards.CONTEXT -> RECOGNITION_ORDINAL
    }
}

/**
 * How a transport failure reaches the writer: an unreachable bridge and a timeout
 * are the same "Anki is not answering" to the reader; an error payload and a
 * malformed envelope are ordinary failures. No driver or envelope message is
 * matched anywhere in this mapping (ADR-0065).
 */
private fun AnkiConnectFailure.toAnkiFailure(): AnkiFailure = when (this) {
    AnkiConnectFailure.UNREACHABLE, AnkiConnectFailure.TIMEOUT -> AnkiFailure.UNAVAILABLE
    AnkiConnectFailure.ERROR, AnkiConnectFailure.MALFORMED_ENVELOPE -> AnkiFailure.FAILED
}

/** `Reconnaissance` is template ord 0; `Contexte` is ord 1. */
private const val RECOGNITION_ORDINAL = 0
private const val CONTEXT_ORDINAL = 1

/** The one field the duplicate rule reads back; it is in no template. */
private const val KEY_FIELD = "Key"

private const val ACTION_VERSION = "version"
private const val ACTION_DECK_NAMES = "deckNames"
private const val ACTION_CREATE_DECK = "createDeck"
private const val ACTION_DECK_NAME_FROM_ID = "deckNameFromId"
private const val ACTION_FIND_MODELS = "findModelsByName"
private const val ACTION_MODEL_NAMES = "modelNames"
private const val ACTION_CREATE_MODEL = "createModel"
private const val ACTION_FIND_NOTES = "findNotes"
private const val ACTION_NOTES_INFO = "notesInfo"
private const val ACTION_ADD_NOTE = "addNote"
private const val ACTION_FIND_CARDS = "findCards"
private const val ACTION_CARDS_INFO = "cardsInfo"
private const val ACTION_SUSPEND = "suspend"
