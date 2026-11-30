package app.lekto.integrations.anki

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri

/** One row of `…/decks`. */
internal data class AnkiDeckRow(val id: Long, val name: String)

/** One row of `…/models`: the note type's identity and the shape the bridge verifies. */
internal data class AnkiModelRow(val id: Long, val name: String, val fieldNames: List<String>, val cardCount: Int)

/** One row of `…/models/<id>/templates`: a template's ord and the body the bridge compares. */
internal data class AnkiTemplateRow(val ordinal: Int, val name: String, val question: String, val answer: String)

/**
 * The provider calls a send makes, transcribed from AnkiDroid's
 * `FlashCardsContract` and `AddContentApi` (ticket #347 spike). It is deliberately
 * a thin adapter: it does not decide whether a note type is compatible, whether a
 * duplicate is exact, or which card to suspend — the bridge decides.
 *
 * Every call is a synchronous binder call, so the bridge runs it on
 * `Dispatchers.IO`. A malformed response is an [AnkiProviderException]; its
 * message never reaches the UI.
 */
internal class AnkiDroidClient(private val resolver: ContentResolver) {

    /** Every deck the provider knows; the caller matches [AnkiDeckRow.name] client-side. */
    fun decks(): List<AnkiDeckRow> {
        val cursor =
            resolver.query(AnkiDroidContract.Decks.CONTENT_URI, AnkiDroidContract.Decks.PROJECTION, null, null, null)
                ?: return emptyList()
        return cursor.use { rows ->
            val idIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Decks.ID)
            val nameIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Decks.NAME)
            buildList {
                while (rows.moveToNext()) {
                    add(AnkiDeckRow(rows.getLong(idIndex), rows.getString(nameIndex).orEmpty()))
                }
            }
        }
    }

    /**
     * Creates [name] and returns its id. AnkiDroid throws
     * [`IllegalArgumentException`] when the name already exists, which the bridge
     * treats as a creation race and resolves by re-querying.
     */
    fun insertDeck(name: String): Long {
        val values = ContentValues().apply { put(AnkiDroidContract.Decks.NAME, name) }
        return resolver.insert(AnkiDroidContract.Decks.CONTENT_URI, values)
            ?.lastPathSegment
            ?.toLongOrNull()
            ?: throw AnkiProviderException("the deck insert returned no id")
    }

    /** Every note type the provider knows; the caller matches [AnkiModelRow.name] client-side. */
    fun models(): List<AnkiModelRow> {
        val cursor =
            resolver.query(AnkiDroidContract.Models.CONTENT_URI, AnkiDroidContract.Models.PROJECTION, null, null, null)
                ?: return emptyList()
        return cursor.use { rows ->
            val idIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Models.ID)
            val nameIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Models.NAME)
            val fieldsIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Models.FIELD_NAMES)
            val cardsIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Models.NUM_CARDS)
            buildList {
                while (rows.moveToNext()) {
                    add(
                        AnkiModelRow(
                            id = rows.getLong(idIndex),
                            name = rows.getString(nameIndex).orEmpty(),
                            fieldNames = rows.getString(fieldsIndex).orEmpty()
                                .split(AnkiDroidContract.FIELD_SEPARATOR),
                            cardCount = rows.getInt(cardsIndex),
                        ),
                    )
                }
            }
        }
    }

    /**
     * The templates of [modelId], in the provider's own order. The bridge compares
     * each one's ord, name and both bodies before reusing an existing note type, so
     * a type with the right fields and card count but different bodies is caught
     * (ticket #353).
     */
    fun templates(modelId: Long): List<AnkiTemplateRow> {
        val modelUri = Uri.withAppendedPath(AnkiDroidContract.Models.CONTENT_URI, modelId.toString())
        val uri = Uri.withAppendedPath(modelUri, "templates")
        val cursor = resolver.query(uri, AnkiDroidContract.Templates.PROJECTION, null, null, null)
            ?: return emptyList()
        return cursor.use { rows ->
            val ordIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Templates.ORD)
            val nameIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Templates.NAME)
            val questionIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Templates.QUESTION_FORMAT)
            val answerIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Templates.ANSWER_FORMAT)
            buildList {
                while (rows.moveToNext()) {
                    add(
                        AnkiTemplateRow(
                            ordinal = rows.getInt(ordIndex),
                            name = rows.getString(nameIndex).orEmpty(),
                            question = rows.getString(questionIndex).orEmpty(),
                            answer = rows.getString(answerIndex).orEmpty(),
                        ),
                    )
                }
            }
        }
    }

    /**
     * Creates the global `Lekto` note type and returns its id. [deckId] only
     * becomes the type's default deck: notes are always bulk-inserted into the
     * target deck instead.
     */
    fun insertModel(deckId: Long): Long {
        val values = ContentValues().apply {
            put(AnkiDroidContract.Models.NAME, LektoNoteType.NAME)
            put(
                AnkiDroidContract.Models.FIELD_NAMES,
                LektoNoteType.FIELD_NAMES.joinToString(AnkiDroidContract.FIELD_SEPARATOR),
            )
            put(AnkiDroidContract.Models.NUM_CARDS, LektoNoteType.TEMPLATES.size)
            put(AnkiDroidContract.Models.DECK_ID, deckId)
            put(AnkiDroidContract.Models.SORT_FIELD_INDEX, 0)
        }
        return resolver.insert(AnkiDroidContract.Models.CONTENT_URI, values)
            ?.lastPathSegment
            ?.toLongOrNull()
            ?: throw AnkiProviderException("the note type insert returned no id")
    }

    /** Writes one template's name and format onto a newly inserted note type. */
    fun updateTemplate(modelId: Long, template: AnkiCardTemplate) {
        val modelUri = Uri.withAppendedPath(AnkiDroidContract.Models.CONTENT_URI, modelId.toString())
        val templatesUri = Uri.withAppendedPath(modelUri, "templates")
        val uri = Uri.withAppendedPath(templatesUri, template.ordinal.toString())
        val values = ContentValues().apply {
            put(AnkiDroidContract.Templates.NAME, template.name)
            put(AnkiDroidContract.Templates.QUESTION_FORMAT, template.question)
            put(AnkiDroidContract.Templates.ANSWER_FORMAT, template.answer)
        }
        if (resolver.update(uri, values, null, null) <= 0) {
            throw AnkiProviderException("the template update was rejected")
        }
    }

    /**
     * Runs [selection] through libanki's browser search and returns the id of the
     * note whose `Key` field equals [exactKey]. The search itself is a
     * case-insensitive substring match, so the caller's exact comparison is what
     * makes the duplicate rule exact.
     */
    fun findNoteId(selection: String, exactKey: String): Long? {
        val cursor =
            resolver.query(
                AnkiDroidContract.Notes.CONTENT_URI,
                AnkiDroidContract.Notes.PROJECTION,
                selection,
                null,
                null,
            )
                ?: return null
        return cursor.use { rows ->
            val idIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Notes.ID)
            val fieldsIndex = rows.getColumnIndexOrThrow(AnkiDroidContract.Notes.FLDS)
            var foundId: Long? = null
            while (foundId == null && rows.moveToNext()) {
                val key = rows.getString(fieldsIndex)
                    .split(AnkiDroidContract.FIELD_SEPARATOR)
                    .getOrNull(AnkiDroidContract.KEY_FIELD_INDEX)
                if (key == exactKey) foundId = rows.getLong(idIndex)
            }
            foundId
        }
    }

    /**
     * Bulk-inserts [note] into the deck named by `deckId` and returns how many
     * notes Anki added. `bulkInsert` returns a count, never the note id, so the
     * bridge re-runs the duplicate search to find the new note for suspension.
     */
    fun bulkInsertNote(deckId: Long, modelId: Long, note: AnkiNote): Int {
        val uri = AnkiDroidContract.Notes.CONTENT_URI.buildUpon()
            .appendQueryParameter(AnkiDroidContract.Notes.DECK_ID_QUERY_PARAM, deckId.toString())
            .build()
        val values = ContentValues().apply {
            put(AnkiDroidContract.Notes.MID, modelId)
            put(AnkiDroidContract.Notes.FLDS, note.fields.joinToString(AnkiDroidContract.FIELD_SEPARATOR))
            put(AnkiDroidContract.Notes.TAGS, note.tags.joinToString(" "))
        }
        val inserted = resolver.bulkInsert(uri, arrayOf(values))
        if (inserted <= 0) throw AnkiProviderException("the note insert was rejected")
        return inserted
    }

    /**
     * Suspends one card of [noteId]. Suspension is best-effort: the note is
     * already added, so a rejected update leaves both cards and reports nothing
     * extra (issue #344, "a failed suspension adds no error").
     */
    fun suspendCard(noteId: Long, ordinal: Int): Boolean = runCatching {
        val values = ContentValues().apply {
            put(AnkiDroidContract.Schedule.NOTE_ID, noteId)
            put(AnkiDroidContract.Schedule.ORD, ordinal)
            put(AnkiDroidContract.Schedule.SUSPENDED, 1)
        }
        resolver.update(AnkiDroidContract.Schedule.CONTENT_URI, values, null, null) > 0
    }.getOrDefault(false)
}

/** A provider response the bridge cannot use; its message is never shown to the reader. */
internal class AnkiProviderException(message: String) : Exception(message)
