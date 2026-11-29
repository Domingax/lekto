/*
 * Throwaway spike for ticket #347: an in-memory stand-in for AnkiDroid's
 * `CardContentProvider`, registered with Robolectric under the real authority.
 * It implements only the URIs the bridge uses and records every call.
 * Superseded by the integration module's tests (ticket #348); do not ship it.
 *
 * The file name ends in `Test.kt` only because the architecture suite requires
 * every file in a test source set to; it contains a fixture, not a test.
 */
package app.lekto.anki

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/** One provider call, recorded so the test can assert the exact request shape. */
internal data class ProviderCall(
    val operation: String,
    val uri: String,
    val values: Map<String, Any?> = emptyMap(),
    val selection: String? = null,
    val projection: List<String>? = null,
)

/**
 * Mirrors the provider's libanki browser search: `Key:"..."` matches a field
 * that contains the term, which is why the client compares the whole key back.
 */
internal class FakeAnkiProvider : ContentProvider() {

    val calls = mutableListOf<ProviderCall>()

    private val decks = linkedMapOf<Long, String>()
    private val models = linkedMapOf<Long, FakeModel>()
    private val notes = linkedMapOf<Long, FakeNote>()
    private var nextId = 1L

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        calls += ProviderCall("query", uri.toString(), selection = selection, projection = projection?.toList())
        val columns = projection?.toList()
        return when (uri.pathSegments.firstOrNull()) {
            "decks" -> decksCursor(columns)
            "models" -> modelsCursor(columns)
            "notes" -> notesCursor(uri, columns, selection)
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        calls += ProviderCall("insert", uri.toString(), values = values.toMap())
        val required = requireNotNull(values) { "an insert without values is meaningless" }
        return when (uri.pathSegments.firstOrNull()) {
            "decks" -> insertDeck(uri, required)
            "models" -> insertModel(uri, required)
            else -> throw UnsupportedOperationException("the spike only inserts decks and models: $uri")
        }
    }

    override fun bulkInsert(uri: Uri, values: Array<out ContentValues>): Int {
        calls += ProviderCall("bulkInsert", uri.toString(), values = values.firstOrNull().toMap())
        require(uri.pathSegments.firstOrNull() == "notes") { "the spike only bulk-inserts notes: $uri" }
        val deckId = requireNotNull(uri.getQueryParameter(NoteColumns.DECK_ID_QUERY_PARAM)?.toLongOrNull()) {
            "the provider needs $uri to carry a deckId, or the note lands in the note type's default deck"
        }
        values.forEach { insertNote(deckId, it) }
        return values.size
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        calls += ProviderCall("update", uri.toString(), values = values.toMap())
        val required = requireNotNull(values) { "an update without values is meaningless" }
        val segments = uri.pathSegments
        return when {
            segments.firstOrNull() == "schedule" -> suspendCard(required)
            segments.getOrNull(2) == "templates" -> updateTemplate(segments, required)
            else -> throw UnsupportedOperationException("the spike does not implement update on $uri")
        }
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("the bridge never deletes: $uri")

    override fun getType(uri: Uri): String? = null

    fun suspendedOrds(noteId: Long): List<Int> = notes[noteId]?.suspendedOrds?.sorted().orEmpty()

    private fun insertDeck(uri: Uri, values: ContentValues): Uri {
        val name = requireNotNull(values.getAsString(DeckColumns.DECK_NAME)) { "a deck needs a name" }
        require(decks.values.none { it == name }) { "the deck $name already exists" }
        val id = nextId++
        decks[id] = name
        return Uri.withAppendedPath(uri, id.toString())
    }

    private fun insertModel(uri: Uri, values: ContentValues): Uri {
        val name = requireNotNull(values.getAsString(ModelColumns.NAME)) { "a model needs a name" }
        val fieldNames = requireNotNull(values.getAsString(ModelColumns.FIELD_NAMES)) { "a model needs fields" }
            .split(FIELD_SEPARATOR)
        val numCards = requireNotNull(values.getAsInteger(ModelColumns.NUM_CARDS)) { "a model needs a card count" }
        val id = nextId++
        models[id] = FakeModel(id, name, fieldNames, MutableList(numCards) { FakeTemplate("", "", "") })
        return Uri.withAppendedPath(uri, id.toString())
    }

    private fun insertNote(deckId: Long, values: ContentValues) {
        val id = nextId++
        notes[id] = FakeNote(
            id = id,
            modelId = requireNotNull(values.getAsLong(NoteColumns.MID)),
            deckId = deckId,
            fields = requireNotNull(values.getAsString(NoteColumns.FLDS)).split(FIELD_SEPARATOR),
            tags = requireNotNull(values.getAsString(NoteColumns.TAGS)).split(" ").filter { it.isNotBlank() },
        )
    }

    private fun updateTemplate(segments: List<String>, values: ContentValues): Int {
        require(!values.containsKey("mid") && !values.containsKey("ord")) {
            "the provider rejects updates to mid or ord"
        }
        val model = requireNotNull(models[segments[1].toLongOrNull()]) { "unknown note type ${segments[1]}" }
        val ord = requireNotNull(segments.getOrNull(3)?.toIntOrNull()) { "the template URI carries no ord" }
        require(ord in model.templates.indices) { "note type ${model.id} has no template $ord" }
        model.templates[ord] = FakeTemplate(
            name = values.getAsString(CardTemplateColumns.NAME).orEmpty(),
            question = values.getAsString(CardTemplateColumns.QUESTION_FORMAT).orEmpty(),
            answer = values.getAsString(CardTemplateColumns.ANSWER_FORMAT).orEmpty(),
        )
        return 1
    }

    private fun suspendCard(values: ContentValues): Int {
        val noteId = requireNotNull(values.getAsLong(ReviewInfoColumns.NOTE_ID)) { "suspension needs a note id" }
        val note = requireNotNull(notes[noteId]) { "unknown note $noteId" }
        if (values.getAsInteger(ReviewInfoColumns.SUSPEND) == 1) {
            note.suspendedOrds += requireNotNull(values.getAsInteger(ReviewInfoColumns.CARD_ORD)) {
                "suspension needs a card ord"
            }
        }
        return 1
    }

    private fun decksCursor(columns: List<String>?): Cursor {
        val projection = columns ?: DeckColumns.PROJECTION.toList()
        val cursor = MatrixCursor(projection.toTypedArray())
        decks.forEach { (id, name) -> cursor.addRow(projection.map { deckValue(id, name, it) }) }
        return cursor
    }

    private fun deckValue(id: Long, name: String, column: String): Any? = when (column) {
        DeckColumns.DECK_ID -> id
        DeckColumns.DECK_NAME -> name
        else -> null
    }

    private fun modelsCursor(columns: List<String>?): Cursor {
        val projection = columns ?: ModelColumns.PROJECTION.toList()
        val cursor = MatrixCursor(projection.toTypedArray())
        models.values.forEach { model -> cursor.addRow(projection.map { model.value(it) }) }
        return cursor
    }

    private fun notesCursor(uri: Uri, columns: List<String>?, selection: String?): Cursor? {
        val projection = columns ?: NoteColumns.PROJECTION.toList()
        val isSingleNote = uri.pathSegments.size > 1
        val matched = if (isSingleNote) singleNote(uri.pathSegments[1], selection) else selectNotes(selection)
        if (matched.isEmpty()) return null
        val cursor = MatrixCursor(projection.toTypedArray())
        matched.forEach { note -> cursor.addRow(projection.map { note.value(it) }) }
        return cursor
    }

    private fun singleNote(idSegment: String, selection: String?): List<FakeNote> {
        val note = notes[idSegment.toLongOrNull()] ?: return emptyList()
        return if (matches(note, selection)) listOf(note) else emptyList()
    }

    private fun selectNotes(selection: String?): List<FakeNote> = notes.values.filter { matches(it, selection) }

    private fun matches(note: FakeNote, selection: String?): Boolean {
        val terms = QUOTED_TERM.findAll(selection.orEmpty()).associate { it.groupValues[1] to it.groupValues[2] }
        val deckName = decks[note.deckId] ?: return false
        val key = note.fields.getOrNull(KEY_FIELD_INDEX).orEmpty()
        val deckMatches = terms["deck"]?.let { deckName.equals(it.unescape(), ignoreCase = true) } ?: true
        val keyMatches = terms["Key"]?.let { key.contains(it.unescape(), ignoreCase = true) } ?: true
        return deckMatches && keyMatches
    }

    private data class FakeModel(
        val id: Long,
        val name: String,
        val fields: List<String>,
        val templates: MutableList<FakeTemplate>,
    ) {
        fun value(column: String): Any? = when (column) {
            ModelColumns.ID -> id
            ModelColumns.NAME -> name
            ModelColumns.FIELD_NAMES -> fields.joinToString(FIELD_SEPARATOR)
            ModelColumns.NUM_CARDS -> templates.size
            else -> null
        }
    }

    private data class FakeTemplate(val name: String, val question: String, val answer: String)

    private data class FakeNote(
        val id: Long,
        val modelId: Long,
        val deckId: Long,
        val fields: List<String>,
        val tags: List<String>,
        val suspendedOrds: MutableSet<Int> = mutableSetOf(),
    ) {
        fun value(column: String): Any? = when (column) {
            NoteColumns.ID -> id
            NoteColumns.MID -> modelId
            NoteColumns.FLDS -> fields.joinToString(FIELD_SEPARATOR)
            NoteColumns.TAGS -> tags.joinToString(" ")
            else -> null
        }
    }

    private companion object {
        val QUOTED_TERM = Regex("""(\w+):"((?:[^"\\]|\\.)*)"""")
    }
}

private fun ContentValues?.toMap(): Map<String, Any?> =
    this?.valueSet()?.associate { (key, value) -> key to value }.orEmpty()

private fun String.unescape(): String = replace("\\\"", "\"").replace("\\\\", "\\")
