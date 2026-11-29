/*
 * Throwaway spike for ticket #347: proves the AnkiDroid provider request shapes
 * end to end. Superseded by the integration module's tests in `integrations/anki`
 * (ticket #348); do not ship this client or this fake.
 */
package app.lekto.anki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The sequence a real send performs, against a fake provider registered with
 * Robolectric under AnkiDroid's authority. The fake implements only the URIs the
 * bridge uses and records every call, so the test asserts the exact URI and
 * `ContentValues` each step sends.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnkiSpikeTest {

    private lateinit var provider: FakeAnkiProvider
    private lateinit var client: SpikeAnkiClient

    @Before
    fun setUp() {
        provider = Robolectric.setupContentProvider(FakeAnkiProvider::class.java, AUTHORITY)
        client = SpikeAnkiClient(RuntimeEnvironment.getApplication().contentResolver)
    }

    @Test
    fun createDeckNoteTypeAddNoteFindAndSuspend() {
        val deckId = requireNotNull(client.createDeck(DECK_NAME)) { "the deck was not created" }
        val modelId = requireNotNull(client.createNoteType(deckId)) { "the note type was not created" }

        assertEquals(1, client.addNote(deckId, modelId, NOTE_FIELDS, NOTE_TAGS))

        val noteId = requireNotNull(client.findNoteId(DECK_NAME, KEY)) { "the duplicate query found no note" }
        assertTrue(client.suspend(noteId, CONTEXT_ORD))
        assertEquals(listOf(CONTEXT_ORD), provider.suspendedOrds(noteId))

        assertNoteReadsBack(noteId, modelId)
        assertTheClientSentTheContractShapes(noteId, deckId, modelId)
    }

    @Test
    fun duplicateQueryIsNarrowedToAnExactKeyClientSide() {
        val deckId = requireNotNull(client.createDeck(DECK_NAME))
        val modelId = requireNotNull(client.createNoteType(deckId))
        client.addNote(deckId, modelId, noteFields(key = KEY), NOTE_TAGS)
        client.addNote(deckId, modelId, noteFields(key = "$KEY-no"), NOTE_TAGS)

        val found = requireNotNull(client.findNoteId(DECK_NAME, KEY))

        assertEquals(KEY, requireNotNull(client.readNote(found)).fields[KEY_FIELD_INDEX])
        assertNull(client.findNoteId(DECK_NAME, "$KEY-absent"))
    }

    @Test
    fun aDeckInAnotherNameDoesNotMatchTheDuplicateScope() {
        val deckId = requireNotNull(client.createDeck(DECK_NAME))
        val otherDeckId = requireNotNull(client.createDeck("Lekto::Español"))
        val modelId = requireNotNull(client.createNoteType(deckId))
        client.addNote(otherDeckId, modelId, NOTE_FIELDS, NOTE_TAGS)

        assertNull(client.findNoteId(DECK_NAME, KEY))
        assertNotEquals(deckId, otherDeckId)
    }

    private fun assertNoteReadsBack(noteId: Long, modelId: Long) {
        val note = requireNotNull(client.readNote(noteId))
        assertEquals(noteId, note.id)
        assertEquals(modelId, note.modelId)
        assertEquals(NOTE_FIELDS, note.fields)
        assertEquals(NOTE_TAGS, note.tags)
    }

    private fun assertTheClientSentTheContractShapes(noteId: Long, deckId: Long, modelId: Long) {
        val calls = provider.calls
        assertEquals(10, calls.size)
        assertDeckCalls(calls)
        assertModelCalls(calls, deckId, modelId)
        assertNoteCalls(calls, deckId, modelId)
        assertScheduleCall(calls, noteId)
        assertReadBackCall(calls, noteId)
    }

    private fun assertDeckCalls(calls: List<ProviderCall>) {
        assertEquals(
            ProviderCall("query", "${AUTHORITY_URI}/decks", projection = listOf("deck_id", "deck_name")),
            calls[0],
        )
        assertEquals(ProviderCall("insert", "${AUTHORITY_URI}/decks", mapOf("deck_name" to DECK_NAME)), calls[1])
    }

    private fun assertModelCalls(calls: List<ProviderCall>, deckId: Long, modelId: Long) {
        assertEquals("query", calls[2].operation)
        assertEquals("${AUTHORITY_URI}/models", calls[2].uri)

        val insert = calls[3]
        assertEquals("insert", insert.operation)
        assertEquals("${AUTHORITY_URI}/models", insert.uri)
        assertEquals("Lekto", insert.values["name"])
        assertEquals(NOTE_TYPE_FIELD_NAMES.joinToString(FIELD_SEPARATOR), insert.values["field_names"])
        assertEquals(2, insert.values["num_cards"])
        assertEquals(deckId, insert.values["deck_id"])
        assertEquals(0, insert.values["sort_field_index"])

        assertTemplateCall(calls[4], modelId, ExpectedTemplate(0, "Reconnaissance", "{{Word}}"))
        assertTemplateCall(calls[5], modelId, ExpectedTemplate(1, "Contexte", "{{ContextBlank}}"))
    }

    private fun assertTemplateCall(call: ProviderCall, modelId: Long, expected: ExpectedTemplate) {
        assertEquals("update", call.operation)
        assertEquals("${AUTHORITY_URI}/models/$modelId/templates/${expected.ord}", call.uri)
        assertEquals(expected.name, call.values["card_template_name"])
        assertEquals(expected.question, call.values["question_format"])
        assertNotNull(call.values["answer_format"])
    }

    private data class ExpectedTemplate(val ord: Int, val name: String, val question: String)

    private fun assertNoteCalls(calls: List<ProviderCall>, deckId: Long, modelId: Long) {
        val bulkInsert = calls[6]
        assertEquals("bulkInsert", bulkInsert.operation)
        assertEquals("${AUTHORITY_URI}/notes?deckId=$deckId", bulkInsert.uri)
        assertEquals(modelId, bulkInsert.values["mid"])
        assertEquals(NOTE_FIELDS.joinToString(FIELD_SEPARATOR), bulkInsert.values["flds"])
        assertEquals("lekto lekto::fr", bulkInsert.values["tags"])

        val duplicate = calls[7]
        assertEquals("query", duplicate.operation)
        assertEquals("${AUTHORITY_URI}/notes", duplicate.uri)
        assertEquals("""deck:"$DECK_NAME" Key:"$KEY"""", duplicate.selection)
        assertEquals(listOf("_id", "mid", "flds", "tags"), duplicate.projection)
    }

    private fun assertScheduleCall(calls: List<ProviderCall>, noteId: Long) {
        assertEquals(
            ProviderCall(
                "update",
                "${AUTHORITY_URI}/schedule",
                mapOf("note_id" to noteId, "ord" to CONTEXT_ORD, "suspended" to 1),
            ),
            calls[8],
        )
    }

    private fun assertReadBackCall(calls: List<ProviderCall>, noteId: Long) {
        assertEquals("query", calls[9].operation)
        assertEquals("${AUTHORITY_URI}/notes/$noteId", calls[9].uri)
    }

    private fun noteFields(key: String): List<String> = NOTE_FIELDS.toMutableList().also { it[KEY_FIELD_INDEX] = key }

    private companion object {
        const val DECK_NAME = "Lekto::Français"
        const val KEY = "fr:bonjour"
        const val CONTEXT_ORD = 1

        val NOTE_TYPE_FIELD_NAMES = listOf(
            "Word",
            "Translation",
            "Context",
            "ContextBlank",
            "Book",
            "Key",
        )
        val NOTE_FIELDS = listOf(
            "bonjour",
            "hello",
            "Il dit <b>bonjour</b>.",
            "Il dit [...].",
            "Le Petit Prince",
            KEY,
        )
        val NOTE_TAGS = listOf("lekto", "lekto::fr")
    }
}
