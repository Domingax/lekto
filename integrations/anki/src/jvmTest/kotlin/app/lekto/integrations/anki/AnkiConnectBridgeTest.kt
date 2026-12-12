package app.lekto.integrations.anki

import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The desktop driver behind [AnkiBridge] (ticket #432): a saved word becomes one
 * note with the right shape in the right deck, a duplicate adds nothing, and
 * every failure is a typed result rather than a provider sentence.
 *
 * The transport is scripted at its seam, so no test needs Anki or a socket; the
 * one wire-format test lives in [JvmAnkiConnectTransportTest].
 */
class AnkiConnectBridgeTest {

    @Test
    fun `a send creates the deck and note type, adds the mapped note, and reports both cards`() = runBlocking {
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", success(buildJsonArray { }))
        anki.answer("createDeck", success(JsonPrimitive(7)))
        anki.answer("deckNameFromId", success(JsonPrimitive("lekto::Français")))
        anki.answer("createModel", success(JsonPrimitive(1)))
        anki.answer("findNotes", success(buildJsonArray { }))
        anki.answer("addNote", success(JsonPrimitive(42)))

        val result = AnkiConnectBridge(anki.transport()).send(request())

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals(
            listOf("modelNames", "createModel", "createDeck", "deckNameFromId", "findNotes", "addNote"),
            anki.actions(),
        )
        assertTrue("findModelsByName" !in anki.actions(), "an absent type is created without a lookup")
        assertNoteTypeCreated(anki)
        assertSentNote(anki)
    }

    @Test
    fun `an existing note type with the same shape is reused without being recreated`() = runBlocking {
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", modelNames(LektoNoteType.NAME))
        anki.answer("createDeck", success(JsonPrimitive(7)))
        anki.answer("deckNameFromId", success(JsonPrimitive("Lekto::Français")))
        anki.answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
        anki.answer("findNotes", success(buildJsonArray { }))
        anki.answer("addNote", success(JsonPrimitive(42)))

        val result = AnkiConnectBridge(anki.transport()).send(request())

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals(
            listOf("modelNames", "findModelsByName", "createDeck", "deckNameFromId", "findNotes", "addNote"),
            anki.actions(),
        )
        assertTrue("createModel" !in anki.actions(), "a matching type is never recreated")
    }

    @Test
    fun `an existing note type with a different shape is incompatible and never recreated`() = runBlocking {
        val mismatches = listOf(
            compatibleModel(fields = LektoNoteType.FIELD_NAMES - "Key"),
            compatibleModel(
                templates = LektoNoteType.TEMPLATES.map { template ->
                    if (template.ordinal == LektoNoteType.TEMPLATES[1].ordinal) {
                        template.copy(answer = "another answer")
                    } else {
                        template
                    }
                },
            ),
        )

        mismatches.forEach { model ->
            val anki = ScriptedAnkiConnect()
            anki.answer("modelNames", modelNames(LektoNoteType.NAME))
            anki.answer("createDeck", success(JsonPrimitive(7)))
            anki.answer("deckNameFromId", success(JsonPrimitive("Lekto::Français")))
            anki.answer("findModelsByName", success(buildJsonArray { add(model) }))

            val result = AnkiConnectBridge(anki.transport()).send(request())

            assertEquals(AnkiSendResult.Failed(AnkiFailure.INCOMPATIBLE_NOTE_TYPE), result)
            assertEquals(
                listOf("modelNames", "findModelsByName"),
                anki.actions(),
                "an incompatible type never creates a deck",
            )
        }
    }

    @Test
    fun `an exact key in the target deck is a duplicate and adds nothing`() = runBlocking {
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", modelNames(LektoNoteType.NAME))
        anki.answer("createDeck", success(JsonPrimitive(7)))
        anki.answer("deckNameFromId", success(JsonPrimitive("lekto::Français")))
        anki.answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
        anki.answer("findNotes", success(ids(11, 12)))
        anki.answer("notesInfo", success(notesInfo(11L to "fr:other", 12L to "fr:antichambre")))

        val result = AnkiConnectBridge(anki.transport()).send(request())

        assertEquals(AnkiSendResult.AlreadyThere, result)
        assertEquals(
            "deck:\"lekto::Français\" Key:\"fr:antichambre\"",
            anki.request("findNotes").params.getValue("query").jsonPrimitive.content,
        )
        assertEquals(
            listOf("modelNames", "findModelsByName", "createDeck", "deckNameFromId", "findNotes", "notesInfo"),
            anki.actions(),
        )
    }

    @Test
    fun `a key that only shares a prefix with the search result still adds`() = runBlocking {
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", modelNames(LektoNoteType.NAME))
        anki.answer("createDeck", success(JsonPrimitive(7)))
        anki.answer("deckNameFromId", success(JsonPrimitive("lekto::Français")))
        anki.answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
        anki.answer("findNotes", success(ids(11)))
        anki.answer("notesInfo", success(notesInfo(11L to "fr:antichambres")))
        anki.answer("addNote", success(JsonPrimitive(42)))

        val result = AnkiConnectBridge(anki.transport()).send(request())

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals("addNote", anki.actions().last())
    }

    @Test
    fun `the same word sent to another language queries that deck and still adds`() = runBlocking {
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", modelNames(LektoNoteType.NAME))
        anki.answer("createDeck", success(JsonPrimitive(8)))
        anki.answer("deckNameFromId", success(JsonPrimitive("lekto::Español")))
        anki.answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
        anki.answer("findNotes", success(buildJsonArray { }))
        anki.answer("addNote", success(JsonPrimitive(43)))

        val result = AnkiConnectBridge(anki.transport()).send(request(language = "es"))

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals(
            "deck:\"lekto::Español\" Key:\"es:antichambre\"",
            anki.request("findNotes").params.getValue("query").jsonPrimitive.content,
        )
        assertEquals(
            "lekto::Español",
            anki.request("addNote").params.getValue("note").jsonObject.getValue("deckName").jsonPrimitive.content,
        )
    }

    @Test
    fun `transport failures map onto the two port reasons without reading a message`() = runBlocking {
        val mappings = mapOf(
            AnkiConnectFailure.UNREACHABLE to AnkiFailure.UNAVAILABLE,
            AnkiConnectFailure.TIMEOUT to AnkiFailure.UNAVAILABLE,
            AnkiConnectFailure.ERROR to AnkiFailure.FAILED,
            AnkiConnectFailure.MALFORMED_ENVELOPE to AnkiFailure.FAILED,
        )

        mappings.forEach { (transportFailure, portReason) ->
            val anki = ScriptedAnkiConnect()
            anki.answer("modelNames", modelNames(LektoNoteType.NAME))
            anki.answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
            anki.answer("createDeck", AnkiConnectReply.Failure(transportFailure))

            val result = AnkiConnectBridge(anki.transport()).send(request())

            assertEquals(AnkiSendResult.Failed(portReason), result, "$transportFailure")
            assertEquals(
                listOf("modelNames", "findModelsByName", "createDeck"),
                anki.actions(),
                "$transportFailure stopped the send before the note",
            )
        }
    }

    @Test
    fun `availability needs the add-on and an open collection, and probes with the short ceiling`() {
        fun probe(version: AnkiConnectReply, decks: AnkiConnectReply): Pair<AnkiAvailability, ScriptedAnkiConnect> {
            val anki = ScriptedAnkiConnect()
            anki.answer("version", version)
            anki.answer("deckNames", decks)
            return AnkiConnectBridge(anki.transport()).availability() to anki
        }

        val (available, ready) = probe(success(JsonPrimitive(6)), success(buildJsonArray { }))
        val (tooEarly, early) = probe(
            AnkiConnectReply.Failure(AnkiConnectFailure.UNREACHABLE),
            success(
                buildJsonArray {
                },
            ),
        )
        val (noCollection, closed) = probe(
            success(JsonPrimitive(6)),
            AnkiConnectReply.Failure(AnkiConnectFailure.ERROR),
        )

        assertEquals(AnkiAvailability.AVAILABLE, available)
        assertEquals(AnkiAvailability.UNAVAILABLE, tooEarly)
        assertEquals(AnkiAvailability.UNAVAILABLE, noCollection)
        assertEquals(listOf("version", "deckNames"), ready.actions())
        assertEquals(listOf("version"), early.actions())
        assertEquals(
            listOf(ANKI_CONNECT_PROBE_TIMEOUT, ANKI_CONNECT_PROBE_TIMEOUT),
            ready.requests().map { request -> request.timeout },
        )
        assertEquals(listOf("version", "deckNames"), closed.actions())
    }

    @Test
    fun `recognition only creates both cards and suspends the context card`() = runBlocking {
        val anki = standardAnki()
        anki.answer("findCards", success(ids(100, 101)))
        anki.answer("cardsInfo", success(cardsInfo(0 to 100, 1 to 101)))
        anki.answer("suspend", success(JsonPrimitive(true)))

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.RECOGNITION))

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals("nid:42", anki.request("findCards").params.getValue("query").jsonPrimitive.content)
        assertEquals(
            listOf(101L),
            anki.request("suspend").params.getValue("cards").jsonArray.map { card -> card.jsonPrimitive.long },
        )
        assertEquals(true, anki.request("suspend").params.getValue("suspend").jsonPrimitive.content.toBoolean())
    }

    @Test
    fun `context only suspends the recognition card`() = runBlocking {
        val anki = standardAnki()
        anki.answer("findCards", success(ids(100, 101)))
        anki.answer("cardsInfo", success(cardsInfo(0 to 100, 1 to 101)))
        anki.answer("suspend", success(JsonPrimitive(true)))

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.CONTEXT))

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals(
            listOf(100L),
            anki.request("suspend").params.getValue("cards").jsonArray.map { card -> card.jsonPrimitive.long },
        )
    }

    @Test
    fun `the default choice keeps both cards active and suspends nothing`() = runBlocking {
        val anki = standardAnki()

        val result = AnkiConnectBridge(anki.transport()).send(request())

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            result,
        )
        assertEquals(
            listOf("modelNames", "findModelsByName", "createDeck", "deckNameFromId", "findNotes", "addNote"),
            anki.actions(),
        )
    }

    @Test
    fun `a context-only send without a sentence falls back to recognition and suspends nothing`() = runBlocking {
        val anki = standardAnki()

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.CONTEXT, context = null))

        assertEquals(
            AnkiSendResult.Added(recognition = true, context = false, fallbackToRecognition = true),
            result,
        )
        assertEquals(
            listOf("modelNames", "findModelsByName", "createDeck", "deckNameFromId", "findNotes", "addNote"),
            anki.actions(),
        )
    }

    @Test
    fun `a suspension that fails still reports the note as added with the card left active`() = runBlocking {
        val anki = standardAnki()
        anki.answer("findCards", AnkiConnectReply.Failure(AnkiConnectFailure.ERROR))

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.RECOGNITION))

        assertEquals(
            AnkiSendResult.Added(
                recognition = true,
                context = true,
                fallbackToRecognition = false,
                suspendFailed = true,
            ),
            result,
        )
    }

    @Test
    fun `a suspend call that refuses is still an added note with the card left active`() = runBlocking {
        val anki = standardAnki()
        anki.answer("findCards", success(ids(100, 101)))
        anki.answer("cardsInfo", success(cardsInfo(0 to 100, 1 to 101)))
        anki.answer("suspend", AnkiConnectReply.Failure(AnkiConnectFailure.ERROR))

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.RECOGNITION))

        assertEquals(
            AnkiSendResult.Added(
                recognition = true,
                context = true,
                fallbackToRecognition = false,
                suspendFailed = true,
            ),
            result,
        )
    }

    @Test
    fun `a malformed card reply is still an added note with the card left active`() = runBlocking {
        // Anki answered, but with nothing the driver can read as a card: the note
        // landed, so the reader is told the note is in and the card is still
        // active, never that the send failed (ticket #434).
        val anki = standardAnki()
        anki.answer("findCards", success(buildJsonArray { }))

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.RECOGNITION))

        assertEquals(
            AnkiSendResult.Added(
                recognition = true,
                context = true,
                fallbackToRecognition = false,
                suspendFailed = true,
            ),
            result,
        )
    }

    @Test
    fun `a later choice never touches a note already in Anki`() = runBlocking {
        // The choice only shapes a new note: a duplicate stops before addNote,
        // findCards and suspend, so nothing the reader edited in Anki moves.
        val anki = ScriptedAnkiConnect()
        anki.answer("modelNames", modelNames(LektoNoteType.NAME))
        anki.answer("createDeck", success(JsonPrimitive(7)))
        anki.answer("deckNameFromId", success(JsonPrimitive("lekto::Français")))
        anki.answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
        anki.answer("findNotes", success(ids(11)))
        anki.answer("notesInfo", success(notesInfo(11L to "fr:antichambre")))

        val result = AnkiConnectBridge(anki.transport()).send(request(cards = AnkiCards.RECOGNITION))

        assertEquals(AnkiSendResult.AlreadyThere, result)
        assertEquals(
            listOf("modelNames", "findModelsByName", "createDeck", "deckNameFromId", "findNotes", "notesInfo"),
            anki.actions(),
        )
    }
}

private fun assertNoteTypeCreated(anki: ScriptedAnkiConnect) {
    val model = anki.request("createModel").params
    assertEquals(
        listOf("Word", "Translation", "Context", "ContextBlank", "Book", "Key"),
        model.getValue("inOrderFields").jsonArray.map { it.jsonPrimitive.content },
    )
    val templates = model.getValue("cardTemplates").jsonArray.map { template -> template.jsonObject }
    assertEquals(
        listOf("Reconnaissance", "Contexte"),
        templates.map { template -> template.getValue("Name").jsonPrimitive.content },
    )
    assertEquals(
        listOf("{{Word}}", "{{ContextBlank}}"),
        templates.map { template -> template.getValue("Front").jsonPrimitive.content },
    )
    assertEquals(
        LektoNoteType.TEMPLATES.map(AnkiCardTemplate::answer),
        templates.map { template -> template.getValue("Back").jsonPrimitive.content },
    )
    assertEquals("Lekto::Français", anki.request("createDeck").params.getValue("deck").jsonPrimitive.content)
    assertEquals(ANKI_CONNECT_SEND_TIMEOUT, anki.request("createDeck").timeout)
}

private fun assertSentNote(anki: ScriptedAnkiConnect) {
    val note = anki.request("addNote").params.getValue("note").jsonObject
    assertEquals("lekto::Français", note.getValue("deckName").jsonPrimitive.content)
    assertEquals("Lekto", note.getValue("modelName").jsonPrimitive.content)
    assertEquals(
        mapOf(
            "Word" to "antichambre",
            "Translation" to "anteroom; waiting room",
            "Context" to "il rencontra dans son <b>antichambre</b> trois jeunes gens",
            "ContextBlank" to "il rencontra dans son [...] trois jeunes gens",
            "Book" to "Les Trois Mousquetaires",
            "Key" to "fr:antichambre",
        ),
        note.getValue("fields").jsonObject.mapValues { (_, value) -> value.jsonPrimitive.content },
    )
    assertEquals(listOf("lekto", "lekto::fr"), note.getValue("tags").jsonArray.map { it.jsonPrimitive.content })
    assertEquals(
        true,
        note.getValue("options").jsonObject.getValue("allowDuplicate").jsonPrimitive.content.toBoolean(),
    )
}

/** The actions a normal send answers before the card step. */
private fun standardAnki(noteId: Long = 42): ScriptedAnkiConnect = ScriptedAnkiConnect().apply {
    answer("modelNames", modelNames(LektoNoteType.NAME))
    answer("createDeck", success(JsonPrimitive(7)))
    answer("deckNameFromId", success(JsonPrimitive("lekto::Français")))
    answer("findModelsByName", success(buildJsonArray { add(compatibleModel()) }))
    answer("findNotes", success(buildJsonArray { }))
    answer("addNote", success(JsonPrimitive(noteId)))
}

/**
 * The scripted AnkiConnect surface the driver tests share (tickets #432, #435):
 * an answer per action, every call recorded in order, and the peak number of
 * exchanges in flight so a test can prove a batch keeps its requests sequential.
 *
 * A behaviour that differs per call — the second note is the duplicate, say —
 * is scripted with [answerInTurn], so a test never needs a socket or a real Anki.
 */
internal class ScriptedAnkiConnect {

    private val handlers: MutableMap<String, (AnkiConnectRequest) -> AnkiConnectReply> = mutableMapOf()
    private val seen: MutableList<AnkiConnectRequest> = mutableListOf()
    private var inFlight = 0

    /** The most exchanges this transport ever had in flight at once. */
    var peakInFlight: Int = 0
        private set

    fun answer(action: String, reply: AnkiConnectReply) {
        answer(action) { reply }
    }

    fun answer(action: String, replier: (AnkiConnectRequest) -> AnkiConnectReply) {
        handlers[action] = replier
    }

    /** Answers the next calls to [action] with [replies] in order. */
    fun answerInTurn(action: String, vararg replies: AnkiConnectReply) {
        val remaining = ArrayDeque(replies.toList())
        answer(action) { remaining.removeFirst() }
    }

    fun transport(): AnkiConnectTransport = AnkiConnectTransport { request ->
        seen += request
        inFlight++
        peakInFlight = maxOf(peakInFlight, inFlight)
        try {
            handlers[request.action]?.invoke(request)
                ?: error("unscripted AnkiConnect action '${request.action}'")
        } finally {
            inFlight--
        }
    }

    fun actions(): List<String> = seen.map(AnkiConnectRequest::action)

    fun request(action: String): AnkiConnectRequest = seen.single { it.action == action }

    fun requests(): List<AnkiConnectRequest> = seen.toList()
}

internal fun success(value: JsonElement): AnkiConnectReply = AnkiConnectReply.Success(value)

internal fun cardsInfo(vararg cards: Pair<Int, Long>): JsonArray = buildJsonArray {
    cards.forEach { (ordinal, id) ->
        addJsonObject {
            put("cardId", id)
            put("ord", ordinal)
        }
    }
}

internal fun ids(vararg values: Long): JsonArray = buildJsonArray {
    values.forEach { value -> add(JsonPrimitive(value)) }
}

/** The `notesInfo` reply: one note per id, with the `Key` field the driver reads back. */
internal fun notesInfo(vararg entries: Pair<Long, String>): JsonArray = buildJsonArray {
    entries.forEach { (id, key) ->
        addJsonObject {
            put("noteId", id)
            putJsonObject("fields") {
                putJsonObject("Key") {
                    put("value", key)
                    put("order", 5)
                }
            }
        }
    }
}

/** The `modelNames` reply: every note type Anki holds, as AnkiConnect returns it. */
internal fun modelNames(vararg names: String): AnkiConnectReply = success(
    buildJsonArray { names.forEach { name -> add(JsonPrimitive(name)) } },
)

/** The `findModelsByName` entry of a note type with the wanted shape, as AnkiConnect returns it. */
internal fun compatibleModel(
    fields: List<String> = LektoNoteType.FIELD_NAMES,
    templates: List<AnkiCardTemplate> = LektoNoteType.TEMPLATES,
): JsonObject = buildJsonObject {
    put("id", 11)
    put("name", LektoNoteType.NAME)
    putJsonArray("flds") {
        fields.forEachIndexed { ordinal, name ->
            addJsonObject {
                put("name", name)
                put("ord", ordinal)
            }
        }
    }
    putJsonArray("tmpls") {
        templates.forEach { template ->
            addJsonObject {
                put("name", template.name)
                put("ord", template.ordinal)
                put("qfmt", template.question)
                put("afmt", template.answer)
            }
        }
    }
}

internal fun request(
    surface: String = "antichambre",
    language: String = "fr",
    cards: AnkiCards = AnkiCards.BOTH,
    context: String? = "il rencontra dans son antichambre trois jeunes gens",
): AnkiSendRequest = AnkiSendRequest(
    entry = VocabularyEntry(
        key = WordKey(language, surface),
        surface = surface,
        translation = "anteroom; waiting room",
        contextSentence = context,
    ),
    bookTitle = "Les Trois Mousquetaires",
    target = AnkiTarget(language, cards),
)
