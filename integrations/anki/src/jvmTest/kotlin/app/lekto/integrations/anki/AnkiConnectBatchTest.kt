package app.lekto.integrations.anki

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The desktop driver's batch path (ticket #435): the deck and the note type are
 * prepared once for the whole selection, each word still gets its own note in
 * order, a per-word failure is named and stepped over, and a whole-batch failure
 * stops the batch with one refusal instead of one line per word.
 *
 * The transport is scripted at its seam, so the assertions are about what
 * AnkiConnect sees and what the port reports — never how the bridge is built.
 */
class AnkiConnectBatchTest {

    @Test
    fun `a batch prepares the note type and each deck once, then adds every word in order`() = runBlocking {
        val anki = preparedAnki()
        anki.answerInTurn("addNote", success(JsonPrimitive(42)), success(JsonPrimitive(43)), success(JsonPrimitive(44)))

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(
                request("antichambre", language = "fr"),
                request("sobremesa", language = "es"),
                request("chat", language = "fr"),
            ),
        )

        assertEquals(AnkiBatchResult(added = 3, skipped = 0, failures = emptyList()), result)
        assertEquals(
            listOf(
                "modelNames", "findModelsByName",
                "createDeck", "deckNameFromId",
                "createDeck", "deckNameFromId",
                "findNotes", "addNote",
                "findNotes", "addNote",
                "findNotes", "addNote",
            ),
            anki.actions(),
        )
        assertEquals(
            listOf("Lekto::Français", "Lekto::Español"),
            anki.requests().filter { request ->
                request.action == "createDeck"
            }.map { request -> request.requestedDeck() },
        )
        assertEquals(listOf("lekto::Français", "lekto::Español", "lekto::Français"), anki.sentDecks())
        assertEquals(listOf("antichambre", "sobremesa", "chat"), anki.sentWords())
        assertEquals(
            listOf(
                "deck:\"lekto::Français\" Key:\"fr:antichambre\"",
                "deck:\"lekto::Español\" Key:\"es:sobremesa\"",
                "deck:\"lekto::Français\" Key:\"fr:chat\"",
            ),
            anki.searches(),
        )
        assertEquals(1, anki.peakInFlight, "a batch keeps one exchange in flight at a time")
    }

    @Test
    fun `an empty batch sends nothing and reports no failure`() = runBlocking {
        val anki = ScriptedAnkiConnect()

        val result = AnkiConnectBridge(anki.transport()).sendAll(emptyList())

        assertEquals(AnkiBatchResult(added = 0, skipped = 0, failures = emptyList()), result)
        assertTrue(anki.actions().isEmpty(), "an empty selection never reaches AnkiConnect")
    }

    @Test
    fun `a deck that cannot be prepared fails only its words and the other decks continue`() = runBlocking {
        // Preparation is per deck, not per batch: a Spanish deck that fails must
        // not refuse the French words or leave them unattempted (ticket #438).
        val anki = preparedAnki()
        anki.answer("createDeck") { request ->
            if (request.requestedDeck() == "Lekto::Español") {
                AnkiConnectReply.Failure(AnkiConnectFailure.ERROR)
            } else {
                success(JsonPrimitive(FRENCH_DECK_ID))
            }
        }
        anki.answer("addNote", success(JsonPrimitive(42)))

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(
                request("antichambre", language = "fr"),
                request("sobremesa", language = "es"),
                request("chat", language = "fr"),
            ),
        )

        assertEquals(2, result.added)
        assertEquals(listOf(AnkiWordFailure("sobremesa", AnkiFailure.FAILED)), result.failures)
        assertEquals(null, result.aborted, "one unusable deck is not the whole batch's refusal")
        assertEquals(listOf("antichambre", "chat"), anki.sentWords(), "the French words were still sent")
        assertEquals(listOf("lekto::Français", "lekto::Français"), anki.sentDecks())
    }

    @Test
    fun `an unreachable bridge mid-batch aborts once and leaves the rest unattempted`() = runBlocking {
        val anki = preparedAnki()
        anki.answerInTurn(
            "addNote",
            success(JsonPrimitive(42)),
            AnkiConnectReply.Failure(AnkiConnectFailure.UNREACHABLE),
            success(JsonPrimitive(44)),
        )

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(request("antichambre"), request("bavard"), request("chat")),
        )

        assertEquals(1, result.added)
        assertEquals(AnkiFailure.UNAVAILABLE, result.aborted)
        assertTrue(result.failures.isEmpty(), "the batch's refusal is one line, not a per-word failure")
        assertEquals(1, result.failed)
        assertEquals(listOf("antichambre", "bavard"), anki.sentWords(), "the words after the abort were never tried")
    }

    @Test
    fun `a word that fails for its own reason is named and the batch continues`() = runBlocking {
        val anki = preparedAnki()
        anki.answerInTurn(
            "addNote",
            success(JsonPrimitive(42)),
            AnkiConnectReply.Failure(AnkiConnectFailure.ERROR),
            success(JsonPrimitive(44)),
        )

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(request("antichambre"), request("bavard"), request("chat")),
        )

        assertEquals(2, result.added)
        assertEquals(listOf(AnkiWordFailure("bavard", AnkiFailure.FAILED)), result.failures)
        assertEquals(null, result.aborted)
        assertEquals(listOf("antichambre", "bavard", "chat"), anki.sentWords())
    }

    @Test
    fun `an incompatible note type stops the batch before any deck or note`() = runBlocking {
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", modelNames(LektoNoteType.NAME))
        anki.answer(
            "findModelsByName",
            success(buildJsonArray { add(compatibleModel(fields = LektoNoteType.FIELD_NAMES - "Key")) }),
        )

        val result = AnkiConnectBridge(anki.transport()).sendAll(listOf(request("antichambre"), request("chat")))

        assertEquals(0, result.added)
        assertEquals(AnkiFailure.INCOMPATIBLE_NOTE_TYPE, result.aborted)
        assertTrue(result.failures.isEmpty())
        assertEquals(listOf("modelNames", "findModelsByName"), anki.actions())
    }

    @Test
    fun `words that fell back to recognition are named once and count as added`() = runBlocking {
        val anki = preparedAnki()
        anki.answer("addNote", success(JsonPrimitive(42)))

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(
                request("un", cards = AnkiCards.CONTEXT, context = null),
                request("deux", cards = AnkiCards.CONTEXT, context = null),
            ),
        )

        assertEquals(2, result.added)
        assertEquals(listOf("un", "deux"), result.fallbacks)
        assertTrue(result.failures.isEmpty(), "a fallback is not a failure")
        assertEquals(null, result.aborted)
    }

    @Test
    fun `a duplicate inside a batch is skipped and the batch continues`() = runBlocking {
        val anki = preparedAnki()
        anki.answerInTurn("findNotes", success(ids(11)), success(buildJsonArray { }))
        anki.answer("notesInfo", success(notesInfo(11L to "fr:antichambre")))
        anki.answer("addNote", success(JsonPrimitive(42)))

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(request("antichambre"), request("chat")),
        )

        assertEquals(1, result.skipped)
        assertEquals(1, result.added)
        assertEquals(listOf("chat"), anki.sentWords())
    }

    @Test
    fun `every word of a batch keeps the card choice of a single send`() = runBlocking {
        val anki = preparedAnki()
        anki.answer("addNote", success(JsonPrimitive(42)))
        anki.answer("findCards", success(ids(100, 101)))
        anki.answer("cardsInfo", success(cardsInfo(0 to 100, 1 to 101)))
        anki.answer("suspend", success(JsonPrimitive(true)))

        val result = AnkiConnectBridge(anki.transport()).sendAll(
            listOf(
                request("antichambre", cards = AnkiCards.RECOGNITION),
                request("chat", cards = AnkiCards.RECOGNITION, context = "il caressa son chat"),
            ),
        )

        assertEquals(2, result.added)
        assertEquals(
            listOf(listOf(101L), listOf(101L)),
            anki.requests().filter { request -> request.action == "suspend" }
                .map { request -> request.params.getValue("cards").jsonArray.map { card -> card.jsonPrimitive.long } },
            "the context card is suspended for each word, as in a single send",
        )
    }
}

/** The deck id the scripted Anki gives a language; the name it stores is lowercase under the parent. */
private const val FRENCH_DECK_ID = 7L
private const val SPANISH_DECK_ID = 8L

/**
 * An AnkiConnect ready for a batch's shared preparation: a compatible note type,
 * one deck per language — stored with the parent's lowercase casing — and no
 * duplicates.
 */
private fun preparedAnki(): ScriptedAnkiConnect = ScriptedAnkiConnect().apply {
    answer("modelNames", modelNames(LektoNoteType.NAME))
    answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
    answer("createDeck") { request ->
        success(JsonPrimitive(if (request.requestedDeck() == "Lekto::Español") SPANISH_DECK_ID else FRENCH_DECK_ID))
    }
    answer("deckNameFromId") { request ->
        val deckId = request.params.getValue("deckId").jsonPrimitive.long
        success(JsonPrimitive(if (deckId == SPANISH_DECK_ID) "lekto::Español" else "lekto::Français"))
    }
    answer("findNotes", success(buildJsonArray { }))
}

private fun AnkiConnectRequest.requestedDeck(): String = params.getValue("deck").jsonPrimitive.content

private fun ScriptedAnkiConnect.sentNotes(): List<AnkiConnectRequest> =
    requests().filter { request -> request.action == "addNote" }

private fun ScriptedAnkiConnect.sentWords(): List<String> = sentNotes().map { request ->
    request.params.getValue("note").jsonObject.getValue("fields").jsonObject.getValue("Word").jsonPrimitive.content
}

private fun ScriptedAnkiConnect.sentDecks(): List<String> = sentNotes().map { request ->
    request.params.getValue("note").jsonObject.getValue("deckName").jsonPrimitive.content
}

private fun ScriptedAnkiConnect.searches(): List<String> =
    requests().filter { request -> request.action == "findNotes" }.map { request ->
        request.params.getValue("query").jsonPrimitive.content
    }
