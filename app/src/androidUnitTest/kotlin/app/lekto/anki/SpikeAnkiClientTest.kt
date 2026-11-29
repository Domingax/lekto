/*
 * Throwaway spike for ticket #347: the provider calls a send makes, transcribed
 * from AnkiDroid's `FlashCardsContract` and `AddContentApi`. Superseded by the
 * real driver in `integrations/anki` (ticket #348); do not ship this file.
 *
 * The file name ends in `Test.kt` only because the architecture suite requires
 * every file in a test source set to; it contains a fixture, not a test.
 *
 * Upstream (main, 2026-11):
 * - api/src/main/java/com/ichi2/anki/FlashCardsContract.kt
 * - api/src/main/java/com/ichi2/anki/api/AddContentApi.kt
 */
package app.lekto.anki

import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

internal const val AUTHORITY = "com.ichi2.anki.flashcards"

/** AnkiDroid joins the fields and tags of one note with this separator. */
internal const val FIELD_SEPARATOR = "\u001f"

/** `Key` is the sixth field of the `Lekto` note type. */
internal const val KEY_FIELD_INDEX = 5

internal val AUTHORITY_URI: Uri = Uri.parse("content://$AUTHORITY")

/** The subset of `FlashCardsContract` the bridge uses. */
internal object NoteColumns {
    val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "notes")
    const val DECK_ID_QUERY_PARAM = "deckId"
    const val ID = "_id"
    const val MID = "mid"
    const val TAGS = "tags"
    const val FLDS = "flds"
    val PROJECTION = arrayOf(ID, MID, FLDS, TAGS)
}

internal object ModelColumns {
    val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "models")
    const val ID = "_id"
    const val NAME = "name"
    const val FIELD_NAMES = "field_names"
    const val NUM_CARDS = "num_cards"
    const val CSS = "css"
    const val DECK_ID = "deck_id"
    const val SORT_FIELD_INDEX = "sort_field_index"
    val PROJECTION = arrayOf(ID, NAME, FIELD_NAMES, NUM_CARDS)
}

internal object CardTemplateColumns {
    const val NAME = "card_template_name"
    const val QUESTION_FORMAT = "question_format"
    const val ANSWER_FORMAT = "answer_format"
}

internal object DeckColumns {
    val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "decks")
    const val DECK_ID = "deck_id"
    const val DECK_NAME = "deck_name"
    val PROJECTION = arrayOf(DECK_ID, DECK_NAME)
}

internal object ReviewInfoColumns {
    val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "schedule")
    const val NOTE_ID = "note_id"
    const val CARD_ORD = "ord"
    const val SUSPEND = "suspended"
}

internal data class SpikeNote(val id: Long, val modelId: Long, val fields: List<String>, val tags: List<String>)

/**
 * A minimal AnkiDroid client for the spike: create a deck, create or reuse the
 * `Lekto` note type, bulk-insert into the deck, find by browser search, suspend
 * one card, read the note back.
 */
internal class SpikeAnkiClient(private val resolver: ContentResolver) {

    fun createDeck(name: String): Long? = findDeck(name) ?: insertDeck(name)

    fun createNoteType(deckId: Long): Long? = findNoteType(NOTE_TYPE_NAME) ?: insertNoteType(deckId)

    fun addNote(deckId: Long, modelId: Long, fields: List<String>, tags: List<String>): Int {
        require(fields.size == FIELD_NAMES.size) { "the note needs ${FIELD_NAMES.size} fields, got ${fields.size}" }
        val values = ContentValues().apply {
            put(NoteColumns.MID, modelId)
            put(NoteColumns.FLDS, fields.joinToString(FIELD_SEPARATOR))
            put(NoteColumns.TAGS, tags.joinToString(" "))
        }
        val uri = NoteColumns.CONTENT_URI.buildUpon()
            .appendQueryParameter(NoteColumns.DECK_ID_QUERY_PARAM, deckId.toString())
            .build()
        return resolver.bulkInsert(uri, arrayOf(values))
    }

    fun findNoteId(deckName: String, key: String): Long? {
        val selection = """deck:"${searchTerm(deckName)}" Key:"${searchTerm(key)}""""
        val cursor = resolver.query(NoteColumns.CONTENT_URI, NoteColumns.PROJECTION, selection, null, null)
            ?: return null
        return cursor.use { findExactKey(it, key) }
    }

    fun suspend(noteId: Long, ord: Int): Boolean {
        val values = ContentValues().apply {
            put(ReviewInfoColumns.NOTE_ID, noteId)
            put(ReviewInfoColumns.CARD_ORD, ord)
            put(ReviewInfoColumns.SUSPEND, 1)
        }
        return resolver.update(ReviewInfoColumns.CONTENT_URI, values, null, null) > 0
    }

    fun readNote(noteId: Long): SpikeNote? {
        val uri = Uri.withAppendedPath(NoteColumns.CONTENT_URI, noteId.toString())
        return resolver.query(uri, NoteColumns.PROJECTION, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            SpikeNote(
                id = cursor.getLong(cursor.getColumnIndexOrThrow(NoteColumns.ID)),
                modelId = cursor.getLong(cursor.getColumnIndexOrThrow(NoteColumns.MID)),
                fields = cursor.getString(cursor.getColumnIndexOrThrow(NoteColumns.FLDS)).split(FIELD_SEPARATOR),
                tags = cursor.getString(cursor.getColumnIndexOrThrow(NoteColumns.TAGS)).split(" ")
                    .filter { it.isNotBlank() },
            )
        }
    }

    private fun findDeck(name: String): Long? =
        resolver.query(DeckColumns.CONTENT_URI, DeckColumns.PROJECTION, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DeckColumns.DECK_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DeckColumns.DECK_NAME)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == name) return@use cursor.getLong(idIndex)
            }
            null
        }

    private fun insertDeck(name: String): Long? {
        val values = ContentValues().apply { put(DeckColumns.DECK_NAME, name) }
        return resolver.insert(DeckColumns.CONTENT_URI, values)?.lastPathSegment?.toLongOrNull()
    }

    private fun findNoteType(name: String): Long? =
        resolver.query(ModelColumns.CONTENT_URI, ModelColumns.PROJECTION, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(ModelColumns.ID)
            val nameIndex = cursor.getColumnIndexOrThrow(ModelColumns.NAME)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == name) return@use cursor.getLong(idIndex)
            }
            null
        }

    private fun insertNoteType(deckId: Long): Long? = resolver.insert(ModelColumns.CONTENT_URI, modelValues(deckId))
        ?.lastPathSegment
        ?.toLongOrNull()
        ?.also { modelId ->
            TEMPLATES.forEachIndexed { ord, template -> updateTemplate(modelId, ord, template) }
        }

    private fun modelValues(deckId: Long): ContentValues = ContentValues().apply {
        put(ModelColumns.NAME, NOTE_TYPE_NAME)
        put(ModelColumns.FIELD_NAMES, FIELD_NAMES.joinToString(FIELD_SEPARATOR))
        put(ModelColumns.NUM_CARDS, TEMPLATES.size)
        put(ModelColumns.CSS, null as String?)
        put(ModelColumns.DECK_ID, deckId)
        put(ModelColumns.SORT_FIELD_INDEX, SORT_FIELD_INDEX)
    }

    private fun updateTemplate(modelId: Long, ord: Int, template: Template) {
        val modelUri = Uri.withAppendedPath(ModelColumns.CONTENT_URI, modelId.toString())
        val uri = Uri.withAppendedPath(Uri.withAppendedPath(modelUri, "templates"), ord.toString())
        val values = ContentValues().apply {
            put(CardTemplateColumns.NAME, template.name)
            put(CardTemplateColumns.QUESTION_FORMAT, template.question)
            put(CardTemplateColumns.ANSWER_FORMAT, template.answer)
        }
        resolver.update(uri, values, null, null)
    }

    /**
     * The browser search may match a longer key as a substring, so read the
     * `Key` field back and compare it exactly.
     */
    private fun findExactKey(cursor: Cursor, key: String): Long? {
        val idIndex = cursor.getColumnIndexOrThrow(NoteColumns.ID)
        val fldsIndex = cursor.getColumnIndexOrThrow(NoteColumns.FLDS)
        while (cursor.moveToNext()) {
            val fields = cursor.getString(fldsIndex).split(FIELD_SEPARATOR)
            if (fields.getOrNull(KEY_FIELD_INDEX) == key) return cursor.getLong(idIndex)
        }
        return null
    }

    /** Escapes the characters libanki's quoted search terms treat specially. */
    private fun searchTerm(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

    private data class Template(val name: String, val question: String, val answer: String)

    private companion object {
        const val NOTE_TYPE_NAME = "Lekto"
        const val SORT_FIELD_INDEX = 0

        val FIELD_NAMES = listOf("Word", "Translation", "Context", "ContextBlank", "Book", "Key")

        val TEMPLATES = listOf(
            Template("Reconnaissance", "{{Word}}", "{{Translation}}<br>{{Context}}<br>{{Book}}"),
            Template("Contexte", "{{ContextBlank}}", "{{Word}}<br>{{Translation}}<br>{{Book}}"),
        )
    }
}
