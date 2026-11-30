package app.lekto.integrations.anki

import android.app.Application
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The AnkiDroid driver on a **simulated Android runtime** (issue #344, ticket
 * #349): provisioning the `Lekto` note type and the per-language deck, the
 * duplicate rule, the card suspension, and the failure mappings, all through the
 * real [AnkiDroidBridge] and a fake provider registered under AnkiDroid's
 * authority (see `FakeAnkiProviderTest.kt`).
 *
 * Robolectric runs this on the host JVM, so no emulator and no AnkiDroid install
 * are involved. The fake records every call, so the tests pin the exact URIs,
 * projections and `ContentValues` the driver sends as well as the outcome.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@Suppress("TooManyFunctions") // One driver, one scenario per test; splitting would spread the same fixture.
class AnkiDroidBridgeTest {

    private lateinit var application: Application
    private lateinit var provider: FakeAnkiProvider

    @Before
    fun setUp() {
        application = RuntimeEnvironment.getApplication()
        provider = Robolectric.setupContentProvider(FakeAnkiProvider::class.java, ANKI_AUTHORITY)
        shadowOf(application).denyPermissions(READ_WRITE_PERMISSION)
    }

    // --- Availability ---------------------------------------------------------

    @Test
    fun `availability is not installed when no provider is registered`() {
        assertEquals(AnkiAvailability.NOT_INSTALLED, newBridge(installed = false).availability())
    }

    @Test
    fun `availability is api disabled when AnkiDroid is installed without its provider`() {
        installAnkiDroidPackage(application)

        assertEquals(AnkiAvailability.API_DISABLED, newBridge(installed = false).availability())
    }

    @Test
    fun `availability is api disabled when the provider speaks an older spec`() {
        assertEquals(AnkiAvailability.API_DISABLED, newBridge(spec = 1).availability())
    }

    @Test
    fun `availability is available when the provider advertises spec two`() {
        assertEquals(AnkiAvailability.AVAILABLE, newBridge().availability())
    }

    // --- Provisioning ---------------------------------------------------------

    @Test
    fun `the first send creates the deck and note type and the second reuses them`() {
        val bridge = newBridge()

        assertEquals(added(), send(bridge, request()))
        assertEquals(added(), send(bridge, request(entry = entry(surface = "mer", context = "La mer est calme."))))

        assertEquals(listOf(FRENCH_DECK), provider.deckNames)
        assertEquals(listOf(LEKTO_NOTE_TYPE), provider.modelNames)
        assertEquals(1, provider.calls.count { it.operation == "insert" && it.uri == "$ANKI_AUTHORITY_URI/decks" })
        assertEquals(1, provider.calls.count { it.operation == "insert" && it.uri == "$ANKI_AUTHORITY_URI/models" })
        assertEquals(2, provider.noteCount)
        assertEquals(listOf("fr:bonjour", "fr:mer"), keysIn(FRENCH_DECK))
    }

    @Test
    fun `the note type insert and its template updates use the contract columns`() {
        send(newBridge(), request())

        val modelInsert = modelInsertCall()
        assertEquals(LEKTO_NOTE_TYPE, modelInsert.values["name"])
        assertEquals(NOTE_TYPE_FIELDS.joinToString(UNIT_SEPARATOR), modelInsert.values["field_names"])
        assertEquals(2, modelInsert.values["num_cards"])
        assertEquals(provider.deckId(FRENCH_DECK), modelInsert.values["deck_id"])
        assertEquals(0, modelInsert.values["sort_field_index"])

        val templates = provider.calls.filter { it.operation == "update" && it.uri.contains("/templates/") }
        assertEquals(2, templates.size)
        assertTemplate(templates[0], expectedOrd = 0, name = "Reconnaissance", question = "{{Word}}")
        assertTemplate(templates[1], expectedOrd = 1, name = "Contexte", question = "{{ContextBlank}}")
    }

    @Test
    fun `the deck, note type and note calls use the contract projections and URIs`() {
        send(newBridge(), request())

        val deckQuery = provider.calls.first { it.operation == "query" && it.uri == "$ANKI_AUTHORITY_URI/decks" }
        assertEquals(listOf("deck_id", "deck_name"), deckQuery.projection)

        val modelQuery = provider.calls.first { it.operation == "query" && it.uri == "$ANKI_AUTHORITY_URI/models" }
        assertEquals(listOf("_id", "name", "field_names", "num_cards"), modelQuery.projection)

        val noteQueries = provider.calls.filter { it.operation == "query" && it.uri == "$ANKI_AUTHORITY_URI/notes" }
        assertEquals(2, noteQueries.size)
        noteQueries.forEach { query ->
            assertEquals(listOf("_id", "flds"), query.projection)
            assertEquals("""deck:"$FRENCH_DECK" Key:"fr:bonjour"""", query.selection)
        }

        val bulkInsert = provider.calls.single { it.operation == "bulkInsert" }
        assertEquals("$ANKI_AUTHORITY_URI/notes?deckId=${provider.deckId(FRENCH_DECK)}", bulkInsert.uri)
        assertEquals(provider.modelId(LEKTO_NOTE_TYPE), bulkInsert.values["mid"])
        assertEquals(NOTE_TYPE_FIELDS.size, (bulkInsert.values["flds"] as String).split(UNIT_SEPARATOR).size)
        assertEquals("lekto lekto::fr", bulkInsert.values["tags"])
    }

    @Test
    fun `two reading languages produce two decks and the notes land in theirs`() {
        val bridge = newBridge()

        send(bridge, request())
        send(
            bridge,
            request(
                entry = entry(surface = "hola", context = "Ella dice hola.", language = "es"),
                language = "es",
            ),
        )

        assertEquals(setOf(FRENCH_DECK, SPANISH_DECK), provider.deckNames.toSet())
        assertEquals(listOf("fr:bonjour"), keysIn(FRENCH_DECK))
        assertEquals(listOf("es:hola"), keysIn(SPANISH_DECK))
        assertEquals(1, provider.calls.count { it.operation == "insert" && it.uri == "$ANKI_AUTHORITY_URI/models" })
    }

    @Test
    fun `an existing compatible note type is reused`() {
        provider.addDeck(FRENCH_DECK)
        val modelId = provider.addModel(LEKTO_NOTE_TYPE, NOTE_TYPE_FIELDS, 2, lektoTemplates())

        assertEquals(added(), send(newBridge(), request()))

        assertEquals(modelId, provider.modelId(LEKTO_NOTE_TYPE))
        assertNoNoteTypeWrite()
        assertEquals(1, provider.noteCount)
        val templateQuery = provider.calls.first { call -> call.uri.endsWith("/templates") }
        assertEquals(TEMPLATE_PROJECTION, templateQuery.projection)
    }

    @Test
    fun `an existing note type with other fields is reported and left untouched`() {
        provider.addDeck(FRENCH_DECK)
        provider.addModel(LEKTO_NOTE_TYPE, NOTE_TYPE_FIELDS.take(INCOMPATIBLE_FIELD_COUNT), 2, lektoTemplates())

        assertIncompatible()
    }

    @Test
    fun `an existing note type with another card count is reported and left untouched`() {
        provider.addDeck(FRENCH_DECK)
        provider.addModel(
            LEKTO_NOTE_TYPE,
            NOTE_TYPE_FIELDS,
            INCOMPATIBLE_CARD_COUNT,
            lektoTemplates(INCOMPATIBLE_CARD_COUNT),
        )

        assertIncompatible()
    }

    @Test
    fun `an existing note type with the right fields but other templates is incompatible`() {
        // Six fields and two cards are not enough: the bodies are what the note
        // renders, so a type with a different question is a different card
        // (ticket #353). It is reported without a write.
        provider.addDeck(FRENCH_DECK)
        provider.addModel(
            LEKTO_NOTE_TYPE,
            NOTE_TYPE_FIELDS,
            2,
            lektoTemplates().mapIndexed { index, template ->
                if (index == RECOGNITION_ORDINAL) template.copy(question = "{{Translation}}") else template
            },
        )

        assertIncompatible()
    }

    // --- Duplicates -----------------------------------------------------------

    @Test
    fun `a duplicate key in the target deck is already there and inserts nothing`() {
        val bridge = newBridge()
        send(bridge, request())
        val inserts = noteInsertCount()

        assertEquals(AnkiSendResult.AlreadyThere, send(bridge, request()))

        assertEquals(inserts, noteInsertCount())
        assertEquals(1, provider.noteCount)
    }

    @Test
    fun `the same key in another deck does not block the send`() {
        provider.addDeck(FRENCH_DECK)
        val spanish = provider.addDeck(SPANISH_DECK)
        val modelId = provider.addModel(LEKTO_NOTE_TYPE, NOTE_TYPE_FIELDS, 2, lektoTemplates())
        provider.addNote(spanish, modelId, fields(word = "bonjour", key = "fr:bonjour"))

        assertEquals(added(), send(newBridge(), request()))

        assertEquals(listOf("fr:bonjour"), keysIn(FRENCH_DECK))
        assertEquals(1, provider.notesInDeck(SPANISH_DECK).size)
    }

    @Test
    fun `a note moved out of the target deck does not block a later send`() {
        val bridge = newBridge()
        send(bridge, request())
        val spanish = provider.addDeck(SPANISH_DECK)
        provider.moveNote(provider.noteIdsInDeck(FRENCH_DECK).single(), spanish)

        assertEquals(added(), send(bridge, request()))

        assertEquals(1, provider.notesInDeck(FRENCH_DECK).size)
        assertEquals(1, provider.notesInDeck(SPANISH_DECK).size)
    }

    @Test
    fun `a longer key that contains the key does not count as a duplicate`() {
        provider.addDeck(FRENCH_DECK)
        val modelId = provider.addModel(LEKTO_NOTE_TYPE, NOTE_TYPE_FIELDS, 2, lektoTemplates())
        provider.addNote(requireNotNull(provider.deckId(FRENCH_DECK)), modelId, fields("bonjourno", "fr:bonjourno"))

        assertEquals(added(), send(newBridge(), request()))

        assertEquals(listOf("fr:bonjourno", "fr:bonjour"), keysIn(FRENCH_DECK))
    }

    // --- Cards ----------------------------------------------------------------

    @Test
    fun `recognition only suspends the context card`() {
        assertEquals(
            // The note still has both cards; only the context one is suspended.
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            send(newBridge(), request(cards = AnkiCards.RECOGNITION)),
        )
        assertEquals(listOf(CONTEXT_ORDINAL), provider.suspendedOrds(onlyNoteId()))
    }

    @Test
    fun `context only suspends the recognition card`() {
        assertEquals(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            send(newBridge(), request(cards = AnkiCards.CONTEXT)),
        )
        assertEquals(listOf(RECOGNITION_ORDINAL), provider.suspendedOrds(onlyNoteId()))
    }

    @Test
    fun `both creates both cards and suspends neither`() {
        assertEquals(added(), send(newBridge(), request(cards = AnkiCards.BOTH)))
        assertTrue(provider.suspendedOrds(onlyNoteId()).isEmpty())
        assertFalse(provider.calls.any { it.uri == "$ANKI_AUTHORITY_URI/schedule" })
    }

    @Test
    fun `a note without a context never suspends a card`() {
        assertEquals(
            AnkiSendResult.Added(recognition = true, context = false, fallbackToRecognition = false),
            send(newBridge(), request(entry = entry(context = null), cards = AnkiCards.RECOGNITION)),
        )
        // An empty `ContextBlank` is what makes Anki create no context card; the
        // recognition note and its word are still there (issue #344).
        val fields = provider.notesInDeck(FRENCH_DECK).single()
        assertEquals("bonjour", fields[WORD_FIELD_INDEX])
        assertEquals("", fields[CONTEXT_BLANK_FIELD_INDEX])
        assertTrue(provider.suspendedOrds(onlyNoteId()).isEmpty())
        assertFalse(provider.calls.any { it.uri == "$ANKI_AUTHORITY_URI/schedule" })
    }

    @Test
    fun `context without a context falls back to recognition and suspends nothing`() {
        assertEquals(
            AnkiSendResult.Added(recognition = true, context = false, fallbackToRecognition = true),
            send(newBridge(), request(entry = entry(context = null), cards = AnkiCards.CONTEXT)),
        )
        assertTrue(provider.suspendedOrds(onlyNoteId()).isEmpty())
    }

    // --- Failure mapping ------------------------------------------------------

    @Test
    fun `a denied permission fails the send without touching the provider`() {
        assertEquals(
            AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED),
            send(newBridge(permissionGranted = false), request()),
        )
        assertTrue(provider.calls.isEmpty())
    }

    @Test
    fun `a provider failure is reported as failed`() {
        provider.bulkInsertFailure = IllegalStateException("the database is locked")

        assertEquals(AnkiSendResult.Failed(AnkiFailure.FAILED), send(newBridge(), request()))
        assertEquals(0, provider.noteCount)
    }

    @Test
    fun `a rejected duplicate insert is already there`() {
        provider.bulkInsertFailure = IllegalArgumentException("duplicate key: notes.flds")

        assertEquals(AnkiSendResult.AlreadyThere, send(newBridge(), request()))
        assertEquals(0, provider.noteCount)
    }

    @Test
    fun `a duplicate reported on a wrapped cause is still already there`() {
        // The provider may wrap its insert failure, and the wording is its own:
        // the driver reads the whole cause chain, case-insensitively, so a race
        // is `Already there` rather than a failure the reader could retry forever.
        provider.bulkInsertFailure = IllegalStateException(
            "the insert was rejected",
            IllegalArgumentException("Duplicate note: this card was already added"),
        )

        assertEquals(AnkiSendResult.AlreadyThere, send(newBridge(), request()))
        assertEquals(0, provider.noteCount)
    }

    // --- Helpers --------------------------------------------------------------

    private fun newBridge(
        permissionGranted: Boolean = true,
        installed: Boolean = true,
        spec: Int = 2,
    ): AnkiDroidBridge {
        if (installed) installAnkiProvider(application, spec)
        return AnkiDroidBridge(application, AnkiPermission { permissionGranted })
    }

    private fun send(bridge: AnkiDroidBridge, request: AnkiSendRequest): AnkiSendResult =
        runBlocking { bridge.send(request) }

    private fun entry(
        surface: String = "bonjour",
        translation: String? = "hello",
        context: String? = "Il dit bonjour à midi.",
        language: String = "fr",
    ): VocabularyEntry = VocabularyEntry(
        key = WordKey(language, surface),
        surface = surface,
        translation = translation,
        contextSentence = context,
    )

    private fun request(
        entry: VocabularyEntry = entry(),
        cards: AnkiCards = AnkiCards.BOTH,
        language: String = "fr",
    ): AnkiSendRequest = AnkiSendRequest(entry = entry, bookTitle = BOOK_TITLE, target = AnkiTarget(language, cards))

    private fun fields(word: String, key: String): List<String> = listOf(word, "translation", "", "", BOOK_TITLE, key)

    /** The two real templates, or [count] seed rows when a test needs a third card. */
    private fun lektoTemplates(count: Int = LektoNoteType.TEMPLATES.size): List<SeededTemplate> = List(count) { index ->
        val template = LektoNoteType.TEMPLATES.getOrNull(index)
        SeededTemplate(
            name = template?.name.orEmpty(),
            question = template?.question.orEmpty(),
            answer = template?.answer.orEmpty(),
        )
    }

    private fun added(): AnkiSendResult = AnkiSendResult.Added(
        recognition = true,
        context = true,
        fallbackToRecognition = false,
    )

    private fun keysIn(deckName: String): List<String> = provider.notesInDeck(deckName).map { it[KEY_FIELD_INDEX] }

    private fun onlyNoteId(): Long = requireNotNull(provider.noteIdsInDeck(FRENCH_DECK).singleOrNull())

    private fun noteInsertCount(): Int = provider.calls.count { it.operation == "bulkInsert" }

    private fun modelInsertCall(): ProviderCall =
        provider.calls.single { it.operation == "insert" && it.uri == "$ANKI_AUTHORITY_URI/models" }

    private fun assertTemplate(call: ProviderCall, expectedOrd: Int, name: String, question: String) {
        val modelId = requireNotNull(provider.modelId(LEKTO_NOTE_TYPE))
        assertEquals("$ANKI_AUTHORITY_URI/models/$modelId/templates/$expectedOrd", call.uri)
        assertEquals(name, call.values["card_template_name"])
        assertEquals(question, call.values["question_format"])
        assertTrue((call.values["answer_format"] as String).isNotEmpty())
    }

    private fun assertIncompatible() {
        assertEquals(
            AnkiSendResult.Failed(AnkiFailure.INCOMPATIBLE_NOTE_TYPE),
            send(newBridge(), request()),
        )
        assertNoNoteTypeWrite()
        assertEquals(0, provider.noteCount)
    }

    private fun assertNoNoteTypeWrite() {
        assertEquals(0, provider.calls.count { it.operation == "insert" && it.uri == "$ANKI_AUTHORITY_URI/models" })
        assertEquals(0, provider.calls.count { it.operation == "update" && it.uri.contains("/templates/") })
    }

    private companion object {
        const val BOOK_TITLE = "Le Petit Prince"
        const val READ_WRITE_PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE"
        const val RECOGNITION_ORDINAL = 0
        const val CONTEXT_ORDINAL = 1

        // `Word` is field 0 and `ContextBlank` is field 3 of the `Lekto` type.
        const val WORD_FIELD_INDEX = 0
        const val CONTEXT_BLANK_FIELD_INDEX = 3

        // An existing `Lekto` with a truncated field list or a third card is the
        // shape the bridge must refuse without touching the user's type.
        const val INCOMPATIBLE_FIELD_COUNT = 5
        const val INCOMPATIBLE_CARD_COUNT = 3

        val NOTE_TYPE_FIELDS = listOf("Word", "Translation", "Context", "ContextBlank", "Book", "Key")

        val TEMPLATE_PROJECTION =
            listOf("_id", "model_id", "ord", "card_template_name", "question_format", "answer_format")
    }
}
